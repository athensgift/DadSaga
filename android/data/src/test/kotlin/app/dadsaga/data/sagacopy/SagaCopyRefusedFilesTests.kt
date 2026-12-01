package app.dadsaga.data.sagacopy

import app.dadsaga.application.PhotoStore
import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.data.persistence.FakePhotoCodec
import app.dadsaga.data.persistence.FilePhotoStore
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.FileNotFoundException
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes

/**
 * A file refused through the whole stack, the use case over a real store, real photo files and [ZipSagaCopyFiles]
 * (ADR-0091 §3, §4): each refusal leaves the saga as it was and no photo file behind. The Swift core's
 * `SagaCopyDamagedFilesTests` that need the copy's file are here: "a file that isn't there"; the two `adopt` tests are
 * in `FilePhotoStoreTests`.
 */
class SagaCopyRefusedFilesTests {
    @TempDir
    lateinit var root: Path

    private val bench by lazy { CopyBench(root) }

    private val fullDisk = "write failed: ENOSPC (No space left on device)"

    /** [bytes] as a file the dad picked. */
    private fun file(bytes: ByteArray): Path = root.resolve("picked-${bytes.size}").apply { writeBytes(bytes) }

    /** The copy's [file], its entries changed by [change], checksums made again. */
    private fun changed(
        file: Path,
        change: (MutableList<TestEntry>) -> Unit,
    ): Path {
        val entries = CopyFiles.entries(file.readBytes())
        change(entries)
        return root.resolve("changed").apply { writeBytes(CopyFiles.zip(entries)) }
    }

    private fun MutableList<TestEntry>.secondPhoto(bytes: ByteArray) {
        val at = firstPhoto() + 1
        this[at] = this[at].copy(bytes = bytes)
    }

    /** The photo store, counting what it adopts. */
    private class CountingAdopts(
        private val base: PhotoStore,
    ) : PhotoStore by base {
        var adopted = 0

        override suspend fun adopt(jpeg: ByteArray): String = base.adopt(jpeg).also { adopted += 1 }
    }

    @Test
    fun `given an iPhone's copy, when importing it, then it was made on an iPhone, and so is any file starting pbz`() =
        runTest {
            val (_, target) = bench.copyAndTarget()

            for (start in listOf("pbze" + "x".repeat(200), "pbz", "pbz-")) {
                bench.expectRefused(file(start.toByteArray()).picked(), target, SagaCopyError.MadeOnIPhone)
            }
            bench.expectRefused(file("pb".toByteArray()).picked(), target, SagaCopyError.NotACopy)
        }

    @Test
    fun `given a file that isn't there, when importing it, then it can't be read`() =
        runTest {
            val (_, target) = bench.copyAndTarget()

            bench.expectRefused(root.resolve("nowhere.dadsaga-android").picked(), target, SagaCopyError.Unreadable)
        }

    @Test
    fun `given a file the provider won't open, when importing it, then it can't be read`() =
        runTest {
            val failures =
                listOf(
                    FileNotFoundException("gone"),
                    SecurityException("no grant"),
                    IOException("x"),
                    IllegalArgumentException("bad uri"),
                    IllegalStateException("provider gone"),
                )
            for ((run, failure) in failures.withIndex()) {
                val (file, target) = CopyBench(root.resolve("run$run")).copyAndTarget(opener = { throw failure })

                val thrown = bench.expectRefused(file, target, SagaCopyError.Unreadable)

                assertEquals(failure, thrown.cause)
            }
        }

    @Test
    fun `given the input failing inside a photo, when importing, then it can't be read and the photos are deleted`() =
        runTest {
            lateinit var counting: CountingAdopts
            val old = bench.phone("old")
            bench.fill(old)
            val copy = Path.of(URI(bench.copy(old).uri))
            val bytes = copy.readBytes()
            val entries = CopyFiles.entries(bytes)
            val cut = CopyFiles.localHeader(bytes, entries[entries.firstPhoto() + 2].name) + 40
            val target =
                bench.phone(
                    "target",
                    opener = { FailingAfter(Files.newInputStream(copy), cut) },
                    photos = { store -> CountingAdopts(store).also { counting = it } },
                )

            bench.expectRefused(copy.picked(), target, SagaCopyError.Unreadable)

            assertEquals(2, counting.adopted)
            assertEquals(emptyList<String>(), target.photoFiles())
        }

    @Test
    fun `given a copy whose photo isn't a JPEG, when importing it, then it is damaged and the photos before go`() =
        runTest {
            lateinit var counting: CountingAdopts
            val (file, target) = bench.copyAndTarget(photos = { store -> CountingAdopts(store).also { counting = it } })
            val png = changed(Path.of(URI(file.uri))) { it.secondPhoto(FakePhotoCodec.image("png")) }

            bench.expectRefused(png.picked(), target, SagaCopyError.Damaged)

            assertEquals(1, counting.adopted)
        }

    @Test
    fun `given a copy whose photo is 8193 px, when importing it, then it is damaged, and at 8192 px it opens`() =
        runTest {
            val big = (BigPhotoCodec.BIG + " photo").toByteArray()
            val (file, target) = bench.copyAndTarget(codec = BigPhotoCodec(8193))
            val changed = changed(Path.of(URI(file.uri))) { it.secondPhoto(big) }

            bench.expectRefused(changed.picked(), target, SagaCopyError.Damaged)

            val fits = bench.phone("fits", codec = BigPhotoCodec(8192))
            val opened = bench.restore(fits).open(changed.picked()) {}
            assertTrue(opened.adoptedPhotoIDs.any { fits.photos.storedData(it).contentEquals(big) })
        }

    @Test
    fun `given a full disk while adopting a photo, when importing, then not enough space, no photo left`() =
        runTest {
            val (file, target) = bench.copyAndTarget(photos = { FullAfterOne(it) })

            bench.expectRefused(file, target, SagaCopyError.NotEnoughSpace)

            assertEquals(emptyList<String>(), target.photoFiles())
        }

    @Test
    fun `given a full disk while fetching a photo, when exporting, then not enough space, no copy left`() =
        runTest {
            val old = bench.phone("old", photos = { FullOnRead(it) })
            bench.fill(old)

            val thrown = assertThrows<SagaCopyException> { bench.make(old).execute(bench.madeAt) {} }

            assertEquals(SagaCopyError.NotEnoughSpace, thrown.error)
            assertEquals(emptyList<Path>(), old.copyFiles())
        }

    @Test
    fun `given an Android copy, when importing it, then it opens and is never taken for an iPhone's`() =
        runTest {
            val (file, target) = bench.copyAndTarget()
            val bytes = Path.of(URI(file.uri)).readBytes()

            val opened = bench.restore(target).open(file) {}

            assertEquals(6, opened.adoptedPhotoIDs.size)
            assertArrayEquals("PK".toByteArray(), bytes.copyOf(2))
        }

    /** Adopts the first photo, then finds the disk full. */
    private inner class FullAfterOne(
        private val base: FilePhotoStore,
    ) : PhotoStore by base {
        private var adopted = 0

        override suspend fun adopt(jpeg: ByteArray): String {
            if (adopted++ > 0) throw IOException(fullDisk)
            return base.adopt(jpeg)
        }
    }

    /** Its photos can't be read back: the disk is full, as when the copy itself fills it. */
    private inner class FullOnRead(
        private val base: FilePhotoStore,
    ) : PhotoStore by base {
        override suspend fun storedData(id: String): ByteArray = throw IOException(fullDisk)
    }
}

/** [input], failing once [limit] bytes have been read. */
internal class FailingAfter(
    input: InputStream,
    private val limit: Int,
) : FilterInputStream(input) {
    private var read = 0

    /** Nothing more is said to be waiting at the limit, so a buffer above hands on what came before the failure. */
    override fun available(): Int = minOf(super.available(), limit - read)

    override fun read(): Int {
        if (read >= limit) throw IOException("The connection dropped")
        return super.read().also { if (it >= 0) read += 1 }
    }

    override fun read(
        b: ByteArray,
        off: Int,
        len: Int,
    ): Int {
        if (read >= limit) throw IOException("The connection dropped")
        return super.read(b, off, minOf(len, limit - read)).also { if (it > 0) read += it }
    }
}

package app.dadsaga.data.persistence

import app.dadsaga.domain.uuidOrNull
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText

/**
 * The Swift core's `FilePhotoStoreTests`, the store's half, over real files in a temporary folder with a codec that has
 * no graphics; the codec's half runs on the emulator (`AndroidPhotoCodecTests`). Not ported: `readablePhotos` and
 * `readableWithoutFolder` come with their first caller (2.3b); `place…` and `noFileForAMissingPhoto` are sync's, iOS
 * only (ADR-0084 §8).
 */
class FilePhotoStoreTests {
    @TempDir
    lateinit var directory: Path

    private val folder: Path get() = directory.resolve("photos")

    private fun store(
        codec: PhotoCodec = FakePhotoCodec(),
        maxPixelSize: Int = 2048,
    ) = FilePhotoStore(folder, codec, maxPixelSize)

    /** Where the folder should be, a regular file: Swift's missing App Group, Android's unusable folder. */
    private fun blockFolder() = folder.writeText("not a folder")

    @Test
    fun `given no usable folder for the photos, when saving, then it throws and reading finds nothing`() =
        runTest {
            blockFolder()
            val sut = store()

            assertThrows<Exception> { sut.save(FakePhotoCodec.image()) }
            assertNull(sut.thumbnail(UUID.randomUUID().uuidString, 100))
            sut.delete(UUID.randomUUID().uuidString)
            sut.deleteAll()
        }

    @Test
    fun `given a large image, when saving, then the codec is asked for the limit and its JPEG is stored`() =
        runTest {
            val codec = FakePhotoCodec()
            val sut = store(codec, maxPixelSize = 200)

            val id = sut.save(FakePhotoCodec.image("large"))

            assertEquals(listOf(200), codec.sizesAsked)
            val stored = folder.resolve("$id.jpg").readBytes()
            assertArrayEquals(FakePhotoCodec.JPEG + FakePhotoCodec.image("large"), stored)
        }

    @Test
    fun `given a stored photo, when deleting it, then it can no longer be read`() =
        runTest {
            val sut = store()
            val removed = sut.save(FakePhotoCodec.image("a"))
            val kept = sut.save(FakePhotoCodec.image("b"))

            sut.delete(removed)
            assertNull(sut.thumbnail(removed, 4096))
            assertNotNull(sut.thumbnail(kept, 4096))

            sut.deleteAll()
            assertNull(sut.thumbnail(kept, 4096))
            assertFalse(Files.exists(folder))
        }

    @Test
    fun `given data that is not an image, when saving, then it throws and nothing is written`() =
        runTest {
            val sut = store()

            val thrown = assertThrows<PhotoFileException> { sut.save("not an image".toByteArray()) }

            assertEquals(PhotoFileError.NotAnImage, thrown.error)
            assertFalse(Files.exists(folder))
        }

    @Test
    fun `given an id that looks like a path, when reading or deleting, then nothing outside the folder is touched`() =
        runTest {
            val sut = store()
            sut.save(FakePhotoCodec.image())
            val outside = directory.resolve("outside.jpg")
            outside.writeBytes(FakePhotoCodec.JPEG)

            assertNull(sut.thumbnail("../../etc/hosts", 4096))
            assertNull(sut.thumbnail("../outside", 4096))
            sut.delete("../outside")

            assertTrue(Files.exists(outside))
        }

    @Test
    fun `given a stored photo, when asking for a thumbnail, then one at the size asked`() =
        runTest {
            val sut = store(FakePhotoCodec(side = 1200))
            val id = sut.save(FakePhotoCodec.image())

            assertArrayEquals(
                "thumb300:".toByteArray() + FakePhotoCodec.JPEG + FakePhotoCodec.image(),
                sut.thumbnail(id, 300),
            )
            assertNull(sut.thumbnail(UUID.randomUUID().uuidString, 300))
        }

    @Test
    fun `given a stored photo no larger than asked, when asking for a thumbnail, then the file comes back as is`() =
        runTest {
            val sut = store(FakePhotoCodec(side = 400))
            val id = sut.save(FakePhotoCodec.image())
            val stored = folder.resolve("$id.jpg").readBytes()

            assertArrayEquals(stored, sut.thumbnail(id, 400))
            assertArrayEquals(stored, sut.thumbnail(id, 2048))
            assertArrayEquals("thumb200:".toByteArray() + stored, sut.thumbnail(id, 200))
        }

    @Test
    fun `given saved photos and other files, when listing, then only the photos come back, with a date`() =
        runTest {
            val sut = store()
            val first = sut.save(FakePhotoCodec.image("a"))
            val second = sut.save(FakePhotoCodec.image("b"))
            folder.resolve("notes.txt").writeText("notes")
            folder.resolve("not-a-uuid.jpg").writeBytes(FakePhotoCodec.JPEG)
            Files.createDirectory(folder.resolve("${UUID.randomUUID().uuidString}.jpg"))

            val photos = sut.storedPhotos()

            assertEquals(setOf(first, second), photos.map { it.id }.toSet())
            val now = Instant.now()
            assertTrue(photos.all { Duration.between(it.savedAt, now).abs() < Duration.ofSeconds(60) })
        }

    @Test
    fun `given no photo saved yet, when listing, then there are none`() =
        runTest {
            assertEquals(emptyList<Any>(), store().storedPhotos())
        }

    @Test
    fun `given no usable folder for the photos, when listing, then it throws`() =
        runTest {
            blockFolder()

            assertThrows<Exception> { store().storedPhotos() }
        }

    /** Kotlin only: a save's temporary file and a link are never the store's photos (ADR-0087 §8). */
    @Test
    fun `given a save's temporary file and a link named like a photo, when listing, then neither is listed`() =
        runTest {
            val sut = store()
            val saved = sut.save(FakePhotoCodec.image())
            folder.resolve("${UUID.randomUUID().uuidString}.jpg.part").writeBytes(FakePhotoCodec.JPEG)
            val link = folder.resolve("${UUID.randomUUID().uuidString}.jpg")
            Files.createSymbolicLink(link, folder.resolve("$saved.jpg"))

            assertEquals(listOf(saved), sut.storedPhotos().map { it.id })
            assertNull(sut.thumbnail(link.name.removeSuffix(".jpg"), 4096))
        }

    /** Kotlin only: an id is the name as written, so the sweep deletes the very file it listed (ADR-0087 §8). */
    @Test
    fun `given a photo file named in lowercase, when listing, then its id is the name as written`() =
        runTest {
            Files.createDirectories(folder)
            val lowercase = UUID.randomUUID().toString()
            folder.resolve("$lowercase.jpg").writeBytes(FakePhotoCodec.JPEG)

            assertEquals(listOf(lowercase), store().storedPhotos().map { it.id })
        }

    /** Kotlin only: Swift's ids are uppercase, and a save leaves only its photo, no temporary file. */
    @Test
    fun `given a saved photo, then its id is an uppercase UUID and the folder holds only its file`() =
        runTest {
            val id = store().save(FakePhotoCodec.image())

            assertEquals(uuidOrNull(id)?.uuidString, id)
            assertEquals(listOf("$id.jpg"), folder.listDirectoryEntries().map { it.name })
        }

    /** Kotlin only: no photo is at most 0 px, and Android's decoder refuses such a size by throwing (ADR-0087 §1). */
    @Test
    fun `given a size below one pixel, when asking for a thumbnail, then nothing and no throw`() =
        runTest {
            val sut = store()
            val id = sut.save(FakePhotoCodec.image())

            assertNull(sut.thumbnail(id, 0))
            assertNull(sut.thumbnail(id, -1))
        }

    /** Kotlin only: a file that fails while it is read gives no thumbnail, never a throw (ADR-0087 §1). */
    @Test
    fun `given a photo whose file fails while read, when asking for a thumbnail, then nothing`() =
        runTest {
            val failing =
                object : PhotoCodec by FakePhotoCodec() {
                    override fun longestSide(file: Path): Int? = throw IOException("unreadable")
                }
            val sut = store(failing)
            val id = sut.save(FakePhotoCodec.image())

            assertNull(sut.thumbnail(id, 300))
        }

    /** Kotlin only: start over removes the folder whole, and never follows a link out of it (ADR-0089 §4). */
    @Test
    fun `given a temporary file, a subfolder and a link out, when deleting all, then only the folder goes`() =
        runTest {
            val sut = store()
            sut.save(FakePhotoCodec.image())
            folder.resolve("${UUID.randomUUID().uuidString}.jpg.part").writeBytes(FakePhotoCodec.JPEG)
            Files.createDirectory(folder.resolve("inner")).resolve("kept.txt").writeText("inner")
            val outside = Files.createDirectory(directory.resolve("outside"))
            val keep = outside.resolve("keep.jpg")
            keep.writeBytes(FakePhotoCodec.JPEG)
            Files.createSymbolicLink(folder.resolve("link"), outside)

            sut.deleteAll()

            assertFalse(Files.exists(folder, LinkOption.NOFOLLOW_LINKS))
            assertTrue(Files.exists(keep))
        }
}

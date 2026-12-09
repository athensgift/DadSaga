package app.dadsaga.data.sagacopy

import app.dadsaga.application.PickedFile
import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.data.files.PickedFileSink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path

/**
 * Kotlin only: saving a made copy into the document the dad created in the system's file picker (ADR-0109 §8), the
 * step iOS's `ShareLink` takes. The document is a file here; the provider's own is `SagaCopyFilesDeviceTests`'.
 */
class SagaCopySaveTests {
    @TempDir
    lateinit var root: Path

    private val bench by lazy { CopyBench(root) }

    private val document get() = root.resolve("Downloads/DadSaga.dadsaga-android")

    private suspend fun made(phone: Phone) = bench.fill(phone).let { bench.make(phone).execute(bench.madeAt) {} }

    @Test
    fun `given a made copy, when saved to a document, then it holds the same bytes and opens on another phone`() =
        runTest {
            val old = bench.phone("old")
            val made = made(old)
            Files.createDirectories(document.parent)
            val fractions = mutableListOf<Double>()

            old.files.save(made, document.picked()) { fractions += it }

            assertArrayEquals(Files.readAllBytes(made.file.toPath()), Files.readAllBytes(document))
            assertEquals(1.0, fractions.last())
            assertTrue(fractions.zipWithNext().all { (a, b) -> a <= b })
            assertTrue(Files.exists(made.file.toPath()), "The copy in the cache stays, to be saved again.")
            val new = bench.phone("new")
            bench.restoreCopy(document.picked(), new)
            // The import stores the photos under new ids (ADR-0057 §7); everything else comes back as it was.
            val before = checkNotNull(old.store.wholeSaga.readAll())
            val after = checkNotNull(new.store.wholeSaga.readAll())
            assertEquals(before.profile, after.profile)
            assertEquals(
                before.events.map {
                    it.copy(photoIDs = emptyList())
                },
                after.events.map { it.copy(photoIDs = emptyList()) },
            )
            assertEquals(before.events.map { it.photoIDs.size }, after.events.map { it.photoIDs.size })
        }

    @Test
    fun `given a document whose stream fails at close, when saving, then it throws and the document is deleted`() =
        runTest {
            val sink = Recording(closeFails = IOException("close failed"))
            val phone = bench.phone("phone", sink = sink)

            assertThrows<IOException> { phone.files.save(made(phone), PICKED) {} }

            assertEquals(listOf(PICKED), sink.deleted)
        }

    @Test
    fun `given a full disk, when saving, then it is NotEnoughSpace and the document is deleted`() =
        runTest {
            val sink = Recording(writeFails = IOException("write failed: ENOSPC (No space left on device)"))
            val phone = bench.phone("phone", sink = sink)

            val error = assertThrows<SagaCopyException> { phone.files.save(made(phone), PICKED) {} }

            assertEquals(SagaCopyError.NotEnoughSpace, error.error)
            assertEquals(listOf(PICKED), sink.deleted)
        }

    @Test
    fun `given a save under way, when it is cancelled, then the document is deleted`() =
        runTest {
            val sink = Recording()
            val phone = bench.phone("phone", sink = sink)
            val made = made(phone)
            val caller = CoroutineScope(Job())

            val saving = caller.async { phone.files.save(made, PICKED) { caller.cancel() } }

            assertThrows<CancellationException> { saving.await() }
            assertEquals(listOf(PICKED), sink.deleted)
        }

    @Test
    fun `given a document that can't be opened, when saving, then it throws and nothing is written`() =
        runTest {
            val sink = Recording(openFails = SecurityException("no grant"))
            val phone = bench.phone("phone", sink = sink)

            assertThrows<SecurityException> { phone.files.save(made(phone), PICKED) {} }

            assertFalse(sink.wrote)
        }

    /** A document that records what was written and deleted, failing where the test says. */
    private class Recording(
        private val openFails: RuntimeException? = null,
        private val writeFails: IOException? = null,
        private val closeFails: IOException? = null,
    ) : PickedFileSink {
        val deleted = mutableListOf<PickedFile>()
        var wrote = false

        override fun open(file: PickedFile): OutputStream {
            openFails?.let { throw it }
            return object : OutputStream() {
                override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

                override fun write(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ) {
                    writeFails?.let { throw it }
                    wrote = true
                }

                override fun close() {
                    closeFails?.let { throw it }
                }
            }
        }

        override fun delete(file: PickedFile) {
            deleted += file
        }
    }

    private companion object {
        val PICKED = PickedFile("content://documents/document/42")
    }
}

package app.dadsaga.data.incoming

import app.dadsaga.application.PhotoTakenTime
import app.dadsaga.application.PickedFile
import app.dadsaga.data.files.PickedFileOpener
import app.dadsaga.data.persistence.ImageHeader
import app.dadsaga.data.persistence.PhotoCodec
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.writeBytes

/**
 * The photos brought in as draft copies (ADR-0103 §2–§4), over real files in a temporary folder with a codec and a
 * reader that have no graphics. The real codec, reader and provider run on the emulator
 * (`CachedIncomingPhotoFilesDeviceTests`, `ExifTakenTimeReaderTests`, `SharedFileProviderDeviceTests`).
 */
class CachedIncomingPhotoFilesTests {
    @TempDir
    lateinit var cache: Path

    private val picked: Path get() = cache.resolve("PickedPhotos")
    private val shots: Path get() = cache.resolve("CameraShots")
    private val time = PhotoTakenTime(2026, 11, 29, 18, 4, 5)

    /** An "image" is bytes that start with `image`; its draft copy is `draft:` and those bytes. */
    private class DraftCodec : PhotoCodec {
        val asked = mutableListOf<Pair<Int, Int>>()

        override fun jpeg(
            data: ByteArray,
            maxPixelSize: Int,
            quality: Int,
        ): ByteArray? = error("Picks and shots are decoded from their file")

        override fun jpeg(
            file: Path,
            maxPixelSize: Int,
            quality: Int,
        ): ByteArray? {
            asked += maxPixelSize to quality
            val bytes = Files.readAllBytes(file)
            return if (String(bytes).startsWith("image")) "draft:".toByteArray() + bytes else null
        }

        override fun header(data: ByteArray): ImageHeader? = null

        override fun header(file: Path): ImageHeader? = null
    }

    private val codec = DraftCodec()

    /** The files each reading was asked about, while the file was still there. */
    private val timesRead = mutableListOf<Boolean>()
    private val reader = TakenTimeReader { file -> time.also { timesRead += file.exists() } }

    private val photos =
        mutableMapOf<String, () -> InputStream>(
            "content://photo" to { ByteArrayInputStream("image of a first".toByteArray()) },
            "content://text" to { ByteArrayInputStream("notes".toByteArray()) },
            "content://gone" to { throw FileNotFoundException("gone") },
            "content://revoked" to { throw SecurityException("revoked") },
        )
    private val opener = PickedFileOpener { photos.getValue(it.uri)() }
    private val urisMadeFor = mutableListOf<File>()

    private fun sut(maxPickedBytes: Long = CachedIncomingPhotoFiles.MAX_PICKED_BYTES) =
        CachedIncomingPhotoFiles(picked, shots, opener, codec, reader, {
            urisMadeFor += it
            "content://shot/${it.name}"
        }, maxPickedBytes)

    private fun leftovers(folder: Path) = if (folder.exists()) folder.listDirectoryEntries() else emptyList()

    @Test
    fun `given a picked photo, when brought in, then a draft copy at 2048 and 95, with its time only when asked`() =
        runTest {
            val sut = sut()

            val dated = sut.picked(PickedFile("content://photo"), readsTakenTime = true)
            val undated = sut.picked(PickedFile("content://photo"), readsTakenTime = false)

            assertArrayEquals("draft:image of a first".toByteArray(), dated?.data)
            assertEquals(time, dated?.takenTime)
            assertNull(undated?.takenTime)
            assertEquals(listOf(true), timesRead)
            assertEquals(List(2) { 2048 to 95 }, codec.asked)
            assertEquals(emptyList<Path>(), leftovers(picked))
        }

    @Test
    fun `given a pick past the limit, when brought in, then nothing, and no file stays`() =
        runTest {
            photos["content://huge"] = { ByteArrayInputStream("image".toByteArray() + ByteArray(2_000)) }

            assertNull(sut(maxPickedBytes = 1_000).picked(PickedFile("content://huge"), readsTakenTime = true))
            assertEquals(emptyList<Pair<Int, Int>>(), codec.asked)
            assertEquals(emptyList<Path>(), leftovers(picked))
        }

    @Test
    fun `given a pick that can't be opened, read or decoded, when brought in, then nothing, and no file stays`() =
        runTest {
            val sut = sut()

            for (uri in listOf("content://gone", "content://revoked", "content://text")) {
                assertNull(sut.picked(PickedFile(uri), readsTakenTime = true), uri)
            }
            assertEquals(emptyList<Path>(), leftovers(picked))
        }

    @Test
    fun `given a pick cancelled while it is copied, when brought in, then no file stays`() =
        runTest {
            var copying: Job? = null
            photos["content://slow"] = {
                object : InputStream() {
                    override fun read(): Int = 'i'.code

                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int {
                        copying?.cancel()
                        b.fill('i'.code.toByte(), off, off + len)
                        return len
                    }
                }
            }
            val sut = sut()

            copying = launch { sut.picked(PickedFile("content://slow"), readsTakenTime = true) }
            copying.join()

            assertTrue(copying.isCancelled)
            assertEquals(emptyList<Path>(), leftovers(picked))
        }

    @Test
    fun `given a new camera shot, when made, then a new id whose file in CameraShots is given its Uri`() =
        runTest {
            val sut = sut()

            val first = sut.newCameraShot()!!
            val second = sut.newCameraShot()!!

            assertNotEquals(first.id, second.id)
            assertTrue(shots.exists())
            assertEquals(shots.resolve("${first.id.uuidString}.jpg").toFile(), urisMadeFor.first())
            assertEquals("content://shot/${first.id.uuidString}.jpg", first.uri)
        }

    @Test
    fun `given a shot the camera wrote, when read, then its draft copy with no time, and its file is gone`() =
        runTest {
            val sut = sut()
            val shot = sut.newCameraShot()!!
            urisMadeFor.single().toPath().writeBytes("image from the camera".toByteArray())

            assertArrayEquals("draft:image from the camera".toByteArray(), sut.cameraShot(shot))
            assertEquals(listOf(2048 to 95), codec.asked)
            assertEquals(emptyList<Boolean>(), timesRead)
            assertEquals(emptyList<Path>(), leftovers(shots))
        }

    @Test
    fun `given a shot the camera wrote nothing to, or an empty file, when read, then nothing`() =
        runTest {
            val sut = sut()
            val missing = sut.newCameraShot()!!
            val empty = sut.newCameraShot()!!
            urisMadeFor.last().toPath().writeBytes(ByteArray(0))

            assertNull(sut.cameraShot(missing))
            assertNull(sut.cameraShot(empty))
            assertEquals(emptyList<Pair<Int, Int>>(), codec.asked)
            assertEquals(emptyList<Path>(), leftovers(shots))
        }

    @Test
    fun `given a shot the camera came back from with nothing, when discarded, then its file is gone`() =
        runTest {
            val sut = sut()
            val shot = sut.newCameraShot()!!
            urisMadeFor.single().toPath().writeBytes("image, half written".toByteArray())

            sut.discard(shot)

            assertEquals(emptyList<Path>(), leftovers(shots))
        }

    @Test
    fun `given a caller already cancelled, when a shot is read or discarded, then its file is gone all the same`() =
        runTest {
            val sut = sut()
            val read = sut.newCameraShot()!!
            val discarded = sut.newCameraShot()!!
            urisMadeFor.forEach { it.toPath().writeBytes("image with its place".toByteArray()) }

            val reading =
                launch {
                    currentCoroutineContext().job.cancel()
                    sut.cameraShot(read)
                }
            val discarding =
                launch {
                    currentCoroutineContext().job.cancel()
                    sut.discard(discarded)
                }
            reading.join()
            discarding.join()

            assertTrue(reading.isCancelled && discarding.isCancelled)
            assertEquals(emptyList<Path>(), leftovers(shots))
        }

    @Test
    fun `given a cache that can't hold the shots' folder, when a shot is made, then none`() =
        runTest {
            shots.writeBytes(ByteArray(1))

            assertNull(sut().newCameraShot())
        }

    @Test
    fun `given a provider that maps no such file, when a shot is made, then none`() =
        runTest {
            val sut =
                CachedIncomingPhotoFiles(
                    picked,
                    shots,
                    opener,
                    codec,
                    reader,
                    { throw IllegalArgumentException("unmapped") },
                )

            assertNull(sut.newCameraShot())
        }

    @Test
    fun `given files an earlier run left, when the leftovers are discarded, then both folders are gone`() =
        runTest {
            Files.createDirectories(picked)
            Files.createDirectories(shots)
            picked.resolve("A").writeBytes(ByteArray(1))
            shots.resolve("B.jpg").writeBytes(ByteArray(1))

            sut().discardLeftovers()

            assertFalse(picked.exists())
            assertFalse(shots.exists())
        }

    @Test
    fun `given no folders, when the leftovers are discarded, then nothing throws`() =
        runTest {
            sut().discardLeftovers()

            assertFalse(cache.resolve("PickedPhotos").exists())
        }
}

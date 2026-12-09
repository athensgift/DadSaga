package app.dadsaga.data.sagacopy

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.PickedFile
import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.data.persistence.AndroidPhotoCodec
import app.dadsaga.data.persistence.FilePhotoStore
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.UUID

/**
 * The copy's file on the phone itself (ADR-0091 §8): made by [ZipSagaCopyFiles] over the photo store's real JPEGs in
 * the cache, read back through `ContentResolver` with a `file://` Uri, an iPhone's copy and a missing file refused.
 * A full disk isn't here: SELinux refuses an app `/dev/full` (EACCES on Android 16), so `DiskFullTests` read the
 * messages libcore and bionic write. Run by hand on the emulator before a pull request that changes the copy's file:
 * `./gradlew :data:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class SagaCopyFilesDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(context.cacheDir, "SagaCopyFilesDeviceTests")
    private val source = FilePhotoStore(root.toPath().resolve("source"), AndroidPhotoCodec)
    private val target = FilePhotoStore(root.toPath().resolve("target"), AndroidPhotoCodec)
    private val files = ZipSagaCopyFiles.inCache(context.cacheDir, context.contentResolver, "test")

    @Before
    fun clean() {
        root.deleteRecursively()
    }

    @After
    fun tidy() =
        runBlocking {
            files.discardTemporaryFiles()
            root.deleteRecursively()
            Unit
        }

    /** A [width]×[height] picture in two colours. */
    private fun picture(
        width: Int,
        height: Int,
    ): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        for (x in 0 until width / 2) bitmap.setPixel(x, height / 2, Color.BLUE)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private fun copyOf(photoIDs: List<String>): SagaCopy {
        val heroID = UUID.randomUUID()
        val child = Child(name = "Λένα 🌟", birthDay = CalendarDay.of(2026, 3, 14))
        return SagaCopy(
            saga =
                StoredSaga(
                    profile = PlayerProfile(id = heroID, children = listOf(child), heroClassID = "h-chef"),
                    events =
                        listOf(
                            ProgressEvent(
                                authorID = heroID,
                                kind = ProgressEvent.Kind.First("f-first-smile"),
                                childID = child.id,
                                date = Instant.parse("2026-05-02T08:15:00Z"),
                                photoIDs = photoIDs,
                            ),
                        ),
                    outfit = Outfit(),
                    kept = KeptStanding(),
                ),
            answeredOccasionIDs = emptySet(),
            madeAt = Instant.parse("2026-11-30T10:15:30Z"),
        )
    }

    private fun File.picked() = PickedFile(Uri.fromFile(this).toString())

    @Test
    fun givenRealPhotos_whenACopyIsMadeAndReadThroughTheContentResolver_thenTheBytesComeBackUnchanged() =
        runBlocking {
            val ids = listOf(source.save(picture(1200, 900)), source.save(picture(300, 500)))
            val copy = copyOf(ids)

            val made = files.write(copy, photo = { source.storedData(it) }, progress = {})
            assertTrue(made.file.path.startsWith(File(context.cacheDir, SagaCopyFormat.FOLDER_NAME).path))
            assertTrue(made.file.name.endsWith(".${SagaCopyFormat.FILE_EXTENSION}"))
            assertEquals(made.file.length(), made.byteCount)
            val read = files.read(made.file.picked(), adopt = { target.adopt(it) }, progress = {})

            assertEquals(copy.saga.events.map { it.id }, read.saga.events.map { it.id })
            val adopted = read.saga.photoIDs
            assertEquals(2, adopted.size)
            for ((oldID, newID) in ids.zip(adopted)) {
                assertArrayEquals(source.storedData(oldID), target.storedData(newID))
            }
        }

    @Test
    fun givenAUriForAMissingFile_whenReadingIt_thenItCantBeRead() =
        runBlocking {
            val missing = File(root, "nowhere.${SagaCopyFormat.FILE_EXTENSION}")

            try {
                files.read(missing.picked(), adopt = { error("nothing to adopt") }, progress = {})
                fail("The file was read")
            } catch (error: SagaCopyException) {
                assertEquals(SagaCopyError.Unreadable, error.error)
            }
        }

    @Test
    fun givenAnIPhonesCopy_whenReadingIt_thenItWasMadeOnAnIPhoneAndNoPhotoIsStored() =
        runBlocking {
            root.mkdirs()
            val iPhone =
                File(root, "DadSaga.dadsaga").apply {
                    writeBytes("pbze".toByteArray() + ByteArray(4096) { it.toByte() })
                }

            try {
                files.read(iPhone.picked(), adopt = { target.adopt(it) }, progress = {})
                fail("The file was read")
            } catch (error: SagaCopyException) {
                assertEquals(SagaCopyError.MadeOnIPhone, error.error)
            }
            assertTrue(target.storedPhotos().isEmpty())
            assertFalse(File(root, "target").exists())
        }

    /**
     * Saving through the provider (ADR-0109 §8): a document in Downloads that the app makes itself, as the file picker
     * would, needs no permission. The copy's bytes arrive, and it opens again from there.
     */
    @Test
    fun givenADocumentInDownloads_whenACopyIsSavedThere_thenItHoldsTheCopyAndOpensAgain() =
        runBlocking {
            val ids = listOf(source.save(picture(400, 300)))
            val made = files.write(copyOf(ids), photo = { source.storedData(it) }, progress = {})
            val resolver = context.contentResolver
            val values =
                ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, made.file.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.dadsaga.android-copy+zip")
                }
            val document = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            try {
                files.save(made, PickedFile(document.toString()), progress = {})

                val saved = checkNotNull(resolver.openInputStream(document)).use { it.readBytes() }
                assertArrayEquals(made.file.readBytes(), saved)
                val read = files.read(PickedFile(document.toString()), adopt = { target.adopt(it) }, progress = {})
                assertEquals(1, read.saga.photoIDs.size)
            } finally {
                resolver.delete(document, null, null)
            }
        }

    @Suppress("TooGenericExceptionCaught") // A provider refuses with any exception; only the full disk's is wrong.
    @Test
    fun givenADocumentThatDoesntExist_whenSaving_thenItFails() =
        runBlocking {
            val made = files.write(copyOf(emptyList()), photo = { error("no photo") }, progress = {})
            val missing = PickedFile("content://media/external/downloads/2147483646")

            try {
                files.save(made, missing, progress = {})
                fail("A document that doesn't exist can't be written.")
            } catch (expected: Exception) {
                assertFalse(expected is SagaCopyException && expected.error == SagaCopyError.NotEnoughSpace)
            }
        }
}

package app.dadsaga.data.incoming

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.PhotoTakenTime
import app.dadsaga.application.PickedFile
import app.dadsaga.data.HeicFixture
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream

/**
 * A pick brought in through the real opener, codec and reader (ADR-0103 §4, §7): a large photo turned by its EXIF
 * becomes an upright draft copy at most 2048 px with no location and no time left in it, and the HEIC fixture gives a
 * JPEG and its time. Picks are `file://` Uris, which the content resolver opens as it opens the picker's. Run by hand
 * on the emulator (`./gradlew :data:connectedDebugAndroidTest`); `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class CachedIncomingPhotoFilesDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val sut =
        CachedIncomingPhotoFiles.inCache(context.cacheDir, context.contentResolver) { error("No shot in these tests") }
    private val picked = File(context.cacheDir, CachedIncomingPhotoFiles.PICKED_FOLDER)

    /** A 4000 × 3000 photo, its left half red and its right half blue, turned a quarter, with a place and a time. */
    private fun largeTurnedPhoto(): File {
        val file = File(context.cacheDir, "large-turned.jpg")
        val bitmap = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawRect(0f, 0f, 2000f, 3000f, Paint().apply { color = Color.RED })
        canvas.drawRect(2000f, 0f, 4000f, 3000f, Paint().apply { color = Color.BLUE })
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, "37/1,58/1,0/1")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:11:29 18:04:05")
            saveAttributes()
        }
        return file
    }

    @Test
    fun givenALargePhotoTurnedByItsExif_whenPicked_thenAnUprightDraftCopyWithNoPlaceOrTime() =
        runBlocking {
            val photo = largeTurnedPhoto()

            val incoming = requireNotNull(sut.picked(PickedFile(Uri.fromFile(photo).toString()), readsTakenTime = true))
            photo.delete()

            assertEquals(PhotoTakenTime(2026, 11, 29, 18, 4, 5), incoming.takenTime)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(incoming.data, 0, incoming.data.size, options)
            assertEquals("image/jpeg", options.outMimeType)
            assertEquals(1536, options.outWidth)
            assertEquals(2048, options.outHeight)
            val exif = ExifInterface(ByteArrayInputStream(incoming.data))
            assertNull(exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
            assertNull(exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
            assertTrue(picked.listFiles().orEmpty().isEmpty())
        }

    @Test
    fun givenAHeicPhoto_whenPicked_thenAJpegAndItsTime() =
        runBlocking {
            val photo = HeicFixture.file(context.cacheDir)

            val incoming = requireNotNull(sut.picked(PickedFile(Uri.fromFile(photo).toString()), readsTakenTime = true))
            photo.delete()

            assertEquals(PhotoTakenTime(2026, 11, 29, 18, 4, 5), incoming.takenTime)
            assertEquals(0xFF.toByte(), incoming.data[0])
            assertEquals(0xD8.toByte(), incoming.data[1])
        }

    @Test
    fun givenAPickThatIsGone_whenPicked_thenNothing() =
        runBlocking {
            val gone = Uri.fromFile(File(context.cacheDir, "gone.jpg")).toString()

            assertNull(sut.picked(PickedFile(gone), readsTakenTime = true))
        }
}

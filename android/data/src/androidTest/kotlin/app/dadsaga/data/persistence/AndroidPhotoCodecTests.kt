package app.dadsaga.data.persistence

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.data.HeicFixture
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

/**
 * The photo codec's half of the Swift core's `FilePhotoStoreTests`, and what only Android's image classes can show: a
 * photo stored upright, fitted, and without its location, and the headers a copy's photos are checked by (ADR-0089 §5,
 * §6, ADR-0091 §5). Run by hand on the emulator:
 * `./gradlew :data:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class AndroidPhotoCodecTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** A [width]×[height] picture, its left half red and its right half blue. */
    private fun picture(
        width: Int,
        height: Int,
        format: Bitmap.CompressFormat,
    ): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawRect(0f, 0f, width / 2f, height.toFloat(), Paint().apply { color = Color.RED })
        canvas.drawRect(width / 2f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.BLUE })
        val out = ByteArrayOutputStream()
        bitmap.compress(format, 95, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private fun bounds(data: ByteArray) =
        BitmapFactory.Options().apply {
            inJustDecodeBounds = true
            BitmapFactory.decodeByteArray(data, 0, data.size, this)
        }

    private fun file(
        name: String,
        data: ByteArray,
    ): File = File(context.cacheDir, name).apply { writeBytes(data) }

    @Test
    fun givenAPhotoWhoseExifTurnsItAQuarter_whenStored_thenItIsUprightFittedAndWithoutItsLocation() {
        val photo = file("turned.jpg", picture(400, 200, Bitmap.CompressFormat.JPEG))
        ExifInterface(photo.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, "37/1,58/1,0/1")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            saveAttributes()
        }
        assertNotNull(ExifInterface(photo.path).getAttribute(ExifInterface.TAG_GPS_LATITUDE))

        val stored = requireNotNull(AndroidPhotoCodec.jpeg(photo.readBytes(), 100, QUALITY))

        val options = bounds(stored)
        assertEquals("image/jpeg", options.outMimeType)
        assertEquals(50, options.outWidth)
        assertEquals(100, options.outHeight)
        val bitmap = BitmapFactory.decodeByteArray(stored, 0, stored.size)
        assertTrue("red at the top", isRed(bitmap.getPixel(25, 10)))
        assertTrue("blue at the bottom", isBlue(bitmap.getPixel(25, 90)))
        val exif = ExifInterface(ByteArrayInputStream(stored))
        assertNull(exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        // No tag at all (undefined) or "normal": nothing turns the upright pixels again.
        val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
        assertTrue(orientation in setOf(ExifInterface.ORIENTATION_UNDEFINED, ExifInterface.ORIENTATION_NORMAL))
    }

    @Test
    fun givenALargePng_whenStored_thenAJpegNoLargerThanTheLimit() {
        val stored = requireNotNull(AndroidPhotoCodec.jpeg(picture(800, 400, Bitmap.CompressFormat.PNG), 200, QUALITY))

        val options = bounds(stored)
        assertEquals(200, options.outWidth)
        assertEquals(100, options.outHeight)
        assertEquals(0xFF.toByte(), stored[0])
        assertEquals(0xD8.toByte(), stored[1])
    }

    @Test
    fun givenDataThatIsNotAnImage_whenStored_thenNothing() {
        assertNull(AndroidPhotoCodec.jpeg("not an image".toByteArray(), 200, QUALITY))
        assertNull(AndroidPhotoCodec.jpeg(ByteArray(0), 200, QUALITY))
    }

    @Test
    fun givenAStoredPhoto_whenReadingItsHeaderAndItsThumbnail_thenItsSizeAndAFittedCopy() {
        val photo = file("large.jpg", picture(1200, 900, Bitmap.CompressFormat.JPEG)).toPath()
        val text = file("notes.txt", "notes".toByteArray()).toPath()

        assertEquals(1200, AndroidPhotoCodec.header(photo)?.longestSide)
        val thumbnail = requireNotNull(AndroidPhotoCodec.jpeg(photo, 300, QUALITY))
        val options = bounds(thumbnail)
        assertEquals(300, options.outWidth)
        assertEquals(225, options.outHeight)
        assertNull(AndroidPhotoCodec.header(text))
        assertNull(AndroidPhotoCodec.jpeg(text, 300, QUALITY))
    }

    @Test
    fun givenThePhotosOfEntries_whenOneIsSaved_thenItIsInTheAppsFilesFolder() =
        runBlocking {
            val sut = FilePhotoStore.moments(context.filesDir)
            sut.deleteAll()

            val id = sut.save(picture(300, 200, Bitmap.CompressFormat.JPEG))

            val expected = File(context.filesDir, "${FilePhotoStore.FOLDER_NAME}/$id.jpg").toPath()
            assertTrue(Files.isRegularFile(expected))
            assertEquals(listOf(id), sut.storedPhotos().map { it.id })
            sut.deleteAll()
            assertTrue(Files.notExists(expected.parent))
        }

    @Test
    fun givenAStoredJpeg_whenReadingItsHeaderAsBytesAndAsAFile_thenAJpegWithItsLongestSide() =
        runBlocking {
            val sut = FilePhotoStore(context.cacheDir.toPath().resolve("headers"), AndroidPhotoCodec)
            sut.deleteAll()
            val id = sut.save(picture(900, 1600, Bitmap.CompressFormat.JPEG))
            val stored = sut.storedData(id)

            assertEquals(ImageHeader(isJpeg = true, longestSide = 1600), AndroidPhotoCodec.header(stored))
            assertEquals(
                ImageHeader(isJpeg = true, longestSide = 1600),
                AndroidPhotoCodec.header(file("stored.jpg", stored).toPath()),
            )
            sut.deleteAll()
        }

    @Test
    fun givenAPng_whenReadingItsHeader_thenItIsNoJpeg() {
        val png = picture(300, 200, Bitmap.CompressFormat.PNG)

        assertEquals(ImageHeader(isJpeg = false, longestSide = 300), AndroidPhotoCodec.header(png))
        assertEquals(
            ImageHeader(isJpeg = false, longestSide = 300),
            AndroidPhotoCodec.header(file("photo.png", png).toPath()),
        )
    }

    @Test
    fun givenDataThatIsNotAnImage_whenReadingItsHeader_thenNothing() {
        assertNull(AndroidPhotoCodec.header("not an image".toByteArray()))
        assertNull(AndroidPhotoCodec.header(ByteArray(0)))
    }

    /** ADR-0103 §4: a draft copy is written at 95, so the store's 82 is the one loss that counts. */
    @Test
    fun givenOnePicture_whenWrittenAt95And82_thenThe95IsLarger() {
        val photo = picture(600, 400, Bitmap.CompressFormat.PNG)

        val draft = requireNotNull(AndroidPhotoCodec.jpeg(photo, 600, 95)).size
        val stored = requireNotNull(AndroidPhotoCodec.jpeg(photo, 600, QUALITY)).size

        assertTrue("$draft > $stored", draft > stored)
    }

    /** ADR-0103 §7: a HEIC from an iPhone or a recent Android phone decodes to a JPEG (`HeicFixture`). */
    @Test
    fun givenAHeicPhoto_whenStored_thenAJpeg() {
        val stored = requireNotNull(AndroidPhotoCodec.jpeg(HeicFixture.bytes(), 2048, QUALITY))

        val options = bounds(stored)
        assertEquals("image/jpeg", options.outMimeType)
        assertEquals(HeicFixture.SIDE, options.outWidth)
        assertEquals(HeicFixture.SIDE, options.outHeight)
    }

    private fun isRed(pixel: Int) = Color.red(pixel) > 200 && Color.blue(pixel) < 60

    private fun isBlue(pixel: Int) = Color.blue(pixel) > 200 && Color.red(pixel) < 60

    private companion object {
        const val QUALITY = FilePhotoStore.STORED_JPEG_QUALITY
    }
}

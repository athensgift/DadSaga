package app.dadsaga.data.incoming

import android.graphics.Bitmap
import android.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.PhotoTakenTime
import app.dadsaga.data.HeicFixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * The Swift core's `ImageIOPhotoTakenTimeReaderTests` on Android's own `ExifInterface` (ADR-0101 §4, ADR-0103 §5, §7),
 * with the HEIC fixture that gates the platform's reader. Run by hand on the emulator
 * (`./gradlew :data:connectedDebugAndroidTest`); `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class ExifTakenTimeReaderTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val time = PhotoTakenTime(2026, 3, 14, 18, 5, 12)

    /** A small JPEG carrying the given dates, written as a camera writes them. */
    private fun jpeg(
        original: String? = null,
        offset: String? = null,
        dateTime: String? = null,
    ): File {
        val file = File.createTempFile("taken", ".jpg", context.cacheDir)
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        ExifInterface(file).apply {
            original?.let { setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, it) }
            offset?.let { setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, it) }
            dateTime?.let { setAttribute(ExifInterface.TAG_DATETIME, it) }
            setAttribute(ExifInterface.TAG_MAKE, "Camera")
            saveAttributes()
        }
        return file
    }

    private fun read(file: File) = ExifTakenTimeReader.takenTime(file.toPath()).also { file.delete() }

    @Test
    fun givenAPhotoWithExifsOriginalTime_whenRead_thenItIsThatWallClockOffsetOrNot() {
        assertEquals(time, read(jpeg(original = "2026:03:14 18:05:12")))
        assertEquals(time, read(jpeg(original = "2026:03:14 18:05:12", offset = "+09:00")))
    }

    @Test
    fun givenAPhotoWithTiffsTimeOnly_whenRead_thenItIsTiffsAndWithBothExifs() {
        assertEquals(time, read(jpeg(dateTime = "2026:03:14 18:05:12")))
        assertEquals(time, read(jpeg(original = "2026:03:14 18:05:12", dateTime = "2020:01:01 00:00:00")))
    }

    @Test
    fun givenAZeroOriginalBesideAGoodDateTime_whenRead_thenItIsTheDateTime() {
        assertEquals(time, read(jpeg(original = "0000:00:00 00:00:00", dateTime = "2026:03:14 18:05:12")))
    }

    @Test
    fun givenAPhotoWithABlankZeroOrNoTimeOrAFileThatIsntAnImage_whenRead_thenThereIsNone() {
        assertNull(read(jpeg(original = "0000:00:00 00:00:00")))
        assertNull(read(jpeg(original = "    :  :     :  :  ")))
        assertNull(read(jpeg()))
        assertNull(read(File(context.cacheDir, "notes.txt").apply { writeBytes(byteArrayOf(1, 2, 3)) }))
        assertNull(ExifTakenTimeReader.takenTime(File(context.cacheDir, "missing.jpg").toPath()))
    }

    /** The gate for the platform's reader (ADR-0103 §5): a HEIC as an iPhone writes it. */
    @Test
    fun givenAHeicPhoto_whenRead_thenItsOriginalTime() {
        assertEquals(PhotoTakenTime(2026, 11, 29, 18, 4, 5), read(HeicFixture.file(context.cacheDir)))
    }
}

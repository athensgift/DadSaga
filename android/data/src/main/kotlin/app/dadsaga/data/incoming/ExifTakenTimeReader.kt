package app.dadsaga.data.incoming

import android.media.ExifInterface
import app.dadsaga.application.PhotoTakenTime
import java.io.IOException
import java.nio.file.Path

/**
 * The taken time from a photo's own metadata, with the platform's `ExifInterface`, no library (ADR-0103 §5): EXIF's
 * `DateTimeOriginal`, else TIFF's `DateTime`, the first that parses, as Swift's `ImageIOPhotoTakenTimeReader` reads
 * them. It reads a file, which HEIF needs to seek in; the image itself is never decoded. Checked on the emulator by
 * `ExifTakenTimeReaderTests`.
 */
internal object ExifTakenTimeReader : TakenTimeReader {
    // A damaged file can raise more than `IOException` from the platform's parser; any of them is no time.
    @Suppress("TooGenericExceptionCaught")
    override fun takenTime(file: Path): PhotoTakenTime? {
        val exif =
            try {
                ExifInterface(file.toFile())
            } catch (_: IOException) {
                null
            } catch (_: RuntimeException) {
                null
            }
        return exif?.let { read ->
            listOf(ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME)
                .firstNotNullOfOrNull { tag -> read.getAttribute(tag)?.let(PhotoTakenTimeText::parse) }
        }
    }
}

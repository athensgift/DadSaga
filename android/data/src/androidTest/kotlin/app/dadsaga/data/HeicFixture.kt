package app.dadsaga.data

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/**
 * `assets/taken-2026-11-29.heic`: a 64 × 64 HEIC, its left half red and its right half blue, with EXIF
 * `DateTimeOriginal` "2026:11:29 18:04:05" and no other date (ADR-0103 §7). Made once on a Mac with ImageIO, as an
 * iPhone writes HEIC: a `CGContext` filled in two halves, then `CGImageDestinationCreateWithURL` of `UTType.heic` with
 * `kCGImagePropertyExifDictionary: [kCGImagePropertyExifDateTimeOriginal: "2026:11:29 18:04:05"]`.
 */
object HeicFixture {
    const val SIDE = 64
    private const val NAME = "taken-2026-11-29.heic"

    /** The fixture's bytes, from the test APK's own assets. */
    fun bytes(): ByteArray =
        InstrumentationRegistry
            .getInstrumentation()
            .context.assets
            .open(NAME)
            .use { it.readBytes() }

    /** The fixture written to [folder], as a pick is cached. */
    fun file(folder: File): File = File(folder, NAME).apply { writeBytes(bytes()) }
}

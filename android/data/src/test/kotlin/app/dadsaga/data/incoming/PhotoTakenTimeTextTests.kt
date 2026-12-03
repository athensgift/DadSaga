package app.dadsaga.data.incoming

import app.dadsaga.application.PhotoTakenTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Swift's `ImageIOPhotoTakenTimeReaderTests`, the parse's half (ADR-0101 §4); the reader's runs on the emulator. */
class PhotoTakenTimeTextTests {
    private val time = PhotoTakenTime(2026, 3, 14, 18, 5, 12)

    @Test
    fun `given a written time, when parsed, then only EXIF's exact form is a time`() {
        assertEquals(time, PhotoTakenTimeText.parse("2026:03:14 18:05:12"))
        assertEquals(time, PhotoTakenTimeText.parse("  2026:03:14 18:05:12\t"))
        // Swift's `.whitespaces`: a line break isn't trimmed.
        assertNull(PhotoTakenTimeText.parse("2026:03:14 18:05:12\n"))
        assertNull(PhotoTakenTimeText.parse("2026-03-14 18:05:12"))
        assertNull(PhotoTakenTimeText.parse("2026:3:14 18:05:12"))
        assertNull(PhotoTakenTimeText.parse("2026:03:14"))
        assertNull(PhotoTakenTimeText.parse("2026:03:14 18:05:12 +02:00"))
        assertNull(PhotoTakenTimeText.parse("2026:03:14 18:05"))
        assertNull(PhotoTakenTimeText.parse("２０２６:03:14 18:05:12"))
    }

    @Test
    fun `given a blank, zero or empty time, when parsed, then there is none`() {
        assertNull(PhotoTakenTimeText.parse("0000:00:00 00:00:00"))
        assertNull(PhotoTakenTimeText.parse("    :  :     :  :  "))
        assertNull(PhotoTakenTimeText.parse(""))
        assertNull(PhotoTakenTimeText.parse("2026:00:14 18:05:12"))
    }

    /** The numbers aren't checked here: 30 February and hour 24 are the use case's to refuse. */
    @Test
    fun `given a time in the exact form that can't be, when parsed, then it is passed on as written`() {
        assertEquals(PhotoTakenTime(2026, 2, 30, 24, 0, 0), PhotoTakenTimeText.parse("2026:02:30 24:00:00"))
    }
}

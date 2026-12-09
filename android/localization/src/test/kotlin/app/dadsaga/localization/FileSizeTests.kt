package app.dadsaga.localization

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

/** A copy's size as iOS's `.byteCount(style: .file)` writes it (ADR-0109 §10): decimal units, one decimal at most. */
class FileSizeTests {
    private val greek = Locale.forLanguageTag("el")

    @Test
    fun `given sizes across the units, when written in English, then decimal units with one decimal at most`() {
        assertEquals("999 B", fileSize(999, Locale.ENGLISH))
        assertEquals("1 kB", fileSize(1_000, Locale.ENGLISH))
        assertEquals("12.3 MB", fileSize(12_345_678, Locale.ENGLISH))
        assertEquals("412 MB", fileSize(412_400_000, Locale.ENGLISH))
        assertEquals("1.2 GB", fileSize(1_240_000_000, Locale.ENGLISH))
        assertEquals("1 MB", fileSize(999_999, Locale.ENGLISH))
        assertEquals("1 GB", fileSize(999_700_000, Locale.ENGLISH))
    }

    @Test
    fun `given a size, when written in Greek, then with the Greek decimal comma`() {
        assertEquals("1,2 GB", fileSize(1_240_000_000, greek))
    }
}

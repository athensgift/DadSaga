package app.dadsaga.filmkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The blurred, darkened copy behind a photo (ADR-0037 §2, ADR-0118 §7). */
class BackdropTests {
    @Test
    fun `given each film's shape, when sizing the backdrop, then it is a tenth of the film and blurs as far as iOS`() {
        assertEquals(108 to 192, Backdrop.width(FilmSpec.VERTICAL) to Backdrop.height(FilmSpec.VERTICAL))
        // iOS's sigma is 4% of the width: 4.32 px and 7.68 px at a tenth of the size.
        assertEquals(4, Backdrop.radius(FilmSpec.VERTICAL))
        assertEquals(7, Backdrop.radius(FilmSpec.WIDE))
    }

    @Test
    fun `given one grey, when blurred and darkened, then it stays even and is lowered by 0_12 in linear light`() {
        // sRGB 188 is 0.5 in linear light; 0.38 is sRGB 166.
        val grey = 0xFF000000.toInt() or (188 shl 16) or (188 shl 8) or 188

        val result = Backdrop.blurredAndDarkened(IntArray(20 * 10) { grey }, 20, 10, 2)

        assertTrue(result.all { it == result.first() })
        assertEquals(166, result.first() and 0xFF)
        assertEquals(0xFF, result.first() ushr 24)
    }

    @Test
    fun `given white beside black, when blurred, then the edge softens across both and plain black stays black`() {
        val black = 0xFF000000.toInt()
        val pixels = IntArray(12 * 3) { if (it % 12 < 6) -1 else black }

        val row = Backdrop.blurredAndDarkened(pixels, 12, 3, 2).take(12).map { it and 0xFF }

        assertEquals(row, row.sortedDescending())
        assertTrue(row[0] in 230..250)
        assertTrue(row[6] > 0)
        assertEquals(0, row[11])
        assertEquals(black, Backdrop.blurredAndDarkened(IntArray(4) { black }, 2, 2, 1).first())
    }
}

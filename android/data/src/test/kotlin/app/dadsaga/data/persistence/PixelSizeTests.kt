package app.dadsaga.data.persistence

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Kotlin only: the size a photo is stored or shown at (ADR-0016, ADR-0089 §5). ImageIO computes it for Swift. */
class PixelSizeTests {
    @Test
    fun `given a size and a limit, when fitting, then the longest side is the limit and nothing grows`() {
        assertEquals(PixelSize(200, 100), PixelSize(800, 400).fitting(200))
        assertEquals(PixelSize(300, 225), PixelSize(1200, 900).fitting(300))
        assertEquals(PixelSize(225, 300), PixelSize(900, 1200).fitting(300))
        assertEquals(PixelSize(10, 10), PixelSize(10, 10).fitting(2048))
        assertEquals(PixelSize(2048, 1), PixelSize(5000, 1).fitting(2048))
        assertEquals(PixelSize(300, 300), PixelSize(1000, 1000).fitting(300))
    }

    @Test
    fun `given a limit below one pixel, when fitting, then every side is one pixel`() {
        assertEquals(PixelSize(1, 1), PixelSize(800, 400).fitting(0))
        assertEquals(PixelSize(1, 1), PixelSize(400, 800).fitting(-5))
    }
}

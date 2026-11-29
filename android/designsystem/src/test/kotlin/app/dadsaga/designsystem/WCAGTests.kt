package app.dadsaga.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WCAGTests {
    @Test
    fun `given grey on white, when measured, then AA's known boundary falls between 767676 and 777777`() {
        assertTrue(WCAG.contrast(0x767676, 0xFFFFFF) >= WCAG.SMALL_TEXT)
        assertTrue(WCAG.contrast(0x777777, 0xFFFFFF) < WCAG.SMALL_TEXT)
    }

    @Test
    fun `given white and black, when measured either way round, then the contrast is 21 to 1`() {
        assertEquals(21.0, WCAG.contrast(0xFFFFFF, 0x000000), 1e-9)
        assertEquals(21.0, WCAG.contrast(0x000000, 0xFFFFFF), 1e-9)
    }

    @Test
    fun `given a blend whose channel falls on a half, when rounded, then it rounds away from zero as Swift does`() {
        // 1 × 0.5 = 0.5 and 3 × 0.5 = 1.5: half to even would give 0 and 2.
        assertEquals(0x010202, WCAG.blend(0x010303, over = 0x000000, opacity = 0.5))
    }

    @Test
    fun `given a tint at full or no opacity, when blended, then it is the tint or the ground`() {
        assertEquals(0x3755CD, WCAG.blend(0x3755CD, over = 0xFFFFFF, opacity = 1.0))
        assertEquals(0xFFFFFF, WCAG.blend(0x3755CD, over = 0xFFFFFF, opacity = 0.0))
    }
}

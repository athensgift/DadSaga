package app.dadsaga.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The celebration burst's frames, iOS's `BurstFrame` (ADR-0100 §6). */
class BurstFrameTests {
    @Test
    fun `given the start and the end, when drawn, then nothing shows`() {
        assertEquals(0.0, BurstFrame(0.0).visibility, 1e-9)
        assertEquals(0.0, BurstFrame(1.0).visibility, 1e-9)
    }

    @Test
    fun `given its course, when drawn, then it fades in over a tenth, holds, and fades out over the last 40 percent`() {
        assertEquals(0.5, BurstFrame(0.05).visibility, 1e-9)
        assertEquals(1.0, BurstFrame(0.3).visibility, 1e-9)
        assertEquals(0.5, BurstFrame(0.8).visibility, 1e-9)
    }

    @Test
    fun `given the sparkles, when drawn, then near and far alternate, largest at 0_4, turning a quarter`() {
        val frame = BurstFrame(0.4)
        assertEquals(0.4, frame.reach(0), 1e-9)
        assertEquals(0.4 * 0.72, frame.reach(1), 1e-9)
        assertEquals(14.0, frame.side(0))
        assertEquals(9.0, frame.side(1))
        assertEquals(1.2, frame.sparkleScale, 1e-9)
        assertEquals(90.0, BurstFrame(1.0).turn, 1e-9)
    }
}

package app.dadsaga.filmkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** When frames are handed to the encoder, and the time each is written under (ADR-0118 §2). */
class FramePacerTests {
    private val ms = 1_000_000L

    @Test
    fun `given frames drawn quickly, when paced, then each waits for its place at 30 a second`() {
        val pacer = FramePacer(30)

        assertEquals(0, pacer.wait(0, 1_000 * ms))
        assertEquals(33_333_333L - ms, pacer.wait(1, 1_001 * ms))
        assertEquals(66_666_666L - 2 * ms, pacer.wait(2, 1_002 * ms))
    }

    @Test
    fun `given a frame late, when the next comes, then the schedule moves and it waits a whole frame`() {
        val pacer = FramePacer(30)
        pacer.wait(0, 0)

        assertEquals(0, pacer.wait(1, 100 * ms))
        // Frame 2 was due at 66 ms: rather than rushing after frame 1, it comes a frame after it.
        assertEquals(33_333_333L, pacer.wait(2, 100 * ms))
    }

    @Test
    fun `given a frame a little late, when the next comes, then it keeps its place and a gap of 5 ms`() {
        val pacer = FramePacer(30)
        pacer.wait(0, 0)

        assertEquals(0, pacer.wait(1, 64 * ms))
        // Frame 2 was due at 66 ms, under 5 ms after frame 1: it waits until 69 ms.
        assertEquals(4 * ms, pacer.wait(2, 65 * ms))
    }

    @Test
    fun `given a vsync time, when the next is asked for, then it is ahead of the clock and after the last`() {
        val pacer = FramePacer(30)

        assertEquals(110 * ms, pacer.vsync(100 * ms, 0))
        assertEquals(115 * ms, pacer.vsync(100 * ms, 110 * ms))
    }

    @Test
    fun `given frame numbers, when timed, then each is its number over the rate, never the clock`() {
        assertEquals(listOf(0L, 33_333L, 66_666L, 100_000L), (0..3).map { presentationMicros(it, 30) })
        assertEquals(90_066_666L, presentationMicros(2702, 30))
    }
}

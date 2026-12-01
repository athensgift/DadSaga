package app.dadsaga.heroart

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.PI

/** iOS's `HeroPose(time:)`, ported (ADR-0095 §2): not recorded, so tested here by its formulas. */
class HeroPoseTests {
    @Test
    fun `given the clock at zero, when posed, then every wave is at its middle and the eyes are mid-blink`() {
        val pose = HeroPose.at(0.0)

        assertEquals(0.0, pose.bob, TOLERANCE)
        assertEquals(1.0, pose.breath, TOLERANCE)
        assertEquals(0.0, pose.look, TOLERANCE)
        assertEquals(0.0, pose.sway, TOLERANCE)
        assertEquals(0.5, pose.glow, TOLERANCE)
        assertEquals(0.5, pose.pump, TOLERANCE)
        assertEquals(0.1, pose.eyeScale)
    }

    @Test
    fun `given the top of the bob's wave, when posed, then he is up 2_5 and breathing in`() {
        val pose = HeroPose.at(PI / 4.4)

        assertEquals(2.5, pose.bob, TOLERANCE)
        assertEquals(1.02, pose.breath, TOLERANCE)
    }

    @Test
    fun `given a minute of frames, when posed, then every value stays in its range`() {
        for (frame in 0 until 3600) {
            val pose = HeroPose.at(frame / 60.0)

            assertTrue(pose.bob in -2.5..2.5, "$frame")
            assertTrue(pose.breath in 0.98..1.02, "$frame")
            assertTrue(pose.look in -1.2..1.2, "$frame")
            assertTrue(pose.sway in -4.0..4.0, "$frame")
            assertTrue(pose.glow in 0.0..1.0, "$frame")
            assertTrue(pose.pump in 0.0..1.0, "$frame")
            assertTrue(pose.eyeScale == 0.1 || pose.eyeScale == 1.0, "$frame")
        }
    }

    @Test
    fun `given the blink's 3_6 s cycle, when posed, then the eyes close for its first 0_14 s only`() {
        assertEquals(0.1, HeroPose.at(3.7).eyeScale)
        assertEquals(1.0, HeroPose.at(3.75).eyeScale)
        assertEquals(1.0, HeroPose.at(1.0).eyeScale)
    }

    @Test
    fun `given one period later, when posed, then each wave is where it was`() {
        val t = 1.234

        assertEquals(HeroPose.at(t).bob, HeroPose.at(t + 2 * PI / 2.2).bob, TOLERANCE)
        assertEquals(HeroPose.at(t).sway, HeroPose.at(t + 2 * PI / 1.6).sway, TOLERANCE)
        assertEquals(HeroPose.at(t).look, HeroPose.at(t + 2 * PI / 0.7).look, TOLERANCE)
    }

    private companion object {
        const val TOLERANCE = 1e-12
    }
}

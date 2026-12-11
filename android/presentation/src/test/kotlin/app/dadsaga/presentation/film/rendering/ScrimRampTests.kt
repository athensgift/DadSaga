package app.dadsaga.presentation.film.rendering

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.pow

/**
 * The scrim under a card's words, chosen for `Canvas`'s encoded blending to look as iOS's does in linear light
 * (ADR-0118 §7, ADR-0122 §4), and the shrinking of a line that doesn't fit.
 */
class ScrimRampTests {
    /** White text over [photo] (an encoded grey) under the scrim at [alpha], blended as `Canvas` does. */
    private fun androidGround(
        photo: Double,
        alpha: Double,
    ) = photo * (1 - alpha)

    /** The same ground as iOS's film makes it: blended in linear light with the scrim's own 0.84. */
    private fun iosGround(
        photo: Double,
        t: Double = 1.0,
    ) = ScrimRamp.encode(ScrimRamp.decode(photo) * (1 - 0.84 * t))

    private fun luminance(encoded: Double) = ScrimRamp.decode(encoded)

    private fun contrastWithWhite(ground: Double) = 1.05 / (luminance(ground) + 0.05)

    @Test
    fun `given the solid scrim, when drawn, then its alpha is the one that matches iOS over white`() {
        assertEquals(0.5634, ScrimRamp.alphaAt(1.0), 0.0001)
        assertEquals(0.0, ScrimRamp.alphaAt(0.0), 1e-12)
        assertEquals(iosGround(1.0), androidGround(1.0, ScrimRamp.alphaAt(1.0)), 1e-9)
    }

    @Test
    fun `given a white photo, when white words are drawn on the scrim, then they read at four and a half to one or more`() {
        val contrast = contrastWithWhite(androidGround(1.0, ScrimRamp.alphaAt(1.0)))

        assertTrue(contrast >= 4.5, "contrast $contrast")
    }

    @Test
    fun `given any photo, when the scrim is drawn, then it is never darker than iOS's and at most a little lighter`() {
        var widest = 0.0
        for (step in 0..255) {
            val photo = step / 255.0
            for (stop in 0 until ScrimRamp.STOPS) {
                val t = stop / (ScrimRamp.STOPS - 1).toDouble()
                val android = androidGround(photo, ScrimRamp.alphaAt(t))
                val ios = iosGround(photo, t)
                assertTrue(android >= ios - 1e-9, "darker at $step, t $t")
                widest = maxOf(widest, android - ios)
            }
        }
        assertTrue(widest * 255 < 40, "lighter by ${widest * 255} levels")
    }

    @Test
    fun `given the transfer function, when encoded and decoded, then each level comes back`() {
        for (step in 0..255) {
            val encoded = step / 255.0
            assertEquals(encoded, ScrimRamp.encode(ScrimRamp.decode(encoded)), 1e-9)
        }
        assertEquals(0.5.pow(1 / 2.4) * 1.055 - 0.055, ScrimRamp.encode(0.5), 1e-12)
    }

    @Test
    fun `given a line that fits, when fitted, then it keeps its size, and one that never fits shrinks to six tenths`() {
        assertEquals(1f, FitText.largestScale { true })
        assertEquals(FitText.MINIMUM_SCALE, FitText.largestScale { false })
        val fitted = FitText.largestScale { it <= 0.8f }
        assertTrue(fitted in 0.78f..0.8f, "fitted $fitted")
    }
}

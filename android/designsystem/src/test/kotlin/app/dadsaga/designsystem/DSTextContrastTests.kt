package app.dadsaga.designsystem

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** ADR-0033, as Swift's suite of the same name: text reaches AA on the grounds it is drawn on, in every mode. */
class DSTextContrastTests {
    private val lightGrounds = listOf(DSGround.background.light, DSGround.surface.light)
    private val darkGrounds = listOf(DSGround.background.dark, DSGround.surface.dark)

    @Test
    fun `given primary and secondary text, when on the background or the surface, then it reaches AA in each mode`() {
        for (pair in listOf(DSText.primary, DSText.secondary, DSText.secondaryIncreased)) {
            for (ground in lightGrounds) {
                assertTrue(
                    WCAG.contrast(pair.light, ground) >= WCAG.SMALL_TEXT,
                    "light ${hex(pair.light)} on ${hex(ground)}",
                )
            }
            for (ground in darkGrounds) {
                assertTrue(
                    WCAG.contrast(pair.dark, ground) >= WCAG.SMALL_TEXT,
                    "dark ${hex(pair.dark)} on ${hex(ground)}",
                )
            }
        }
    }

    @Test
    fun `given Increase Contrast, when secondary text changes, then it moves towards the primary text`() {
        val (light, dark) = DSGround.background
        assertTrue(WCAG.contrast(DSText.secondaryIncreased.light, light) > WCAG.contrast(DSText.secondary.light, light))
        assertTrue(WCAG.contrast(DSText.secondaryIncreased.dark, dark) > WCAG.contrast(DSText.secondary.dark, dark))
    }

    @Test
    fun `given a label on a photo, when its ground darkens a white photo, then the label reaches AA`() {
        val ground = WCAG.blend(DSPhotoLabel.ground, over = WHITE, opacity = DSPhotoLabel.groundOpacity)
        assertTrue(
            WCAG.contrast(DSPhotoLabel.text, ground) >= WCAG.SMALL_TEXT,
            "${hex(DSPhotoLabel.text)} on ${hex(ground)}",
        )
    }

    private companion object {
        const val WHITE = 0xFFFFFF
    }
}

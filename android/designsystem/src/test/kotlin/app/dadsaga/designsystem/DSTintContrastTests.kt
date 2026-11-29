package app.dadsaga.designsystem

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** ADR-0032, as Swift's suite of the same name: every tint is readable as text and as a fill, in both modes. */
class DSTintContrastTests {
    private val tints = DSTint.all.values
    private val lightGrounds = listOf(DSGround.background.light, DSGround.surface.light)
    private val darkGrounds = listOf(DSGround.background.dark, DSGround.surface.dark)

    /** The plain grounds, and each one under the tint's own wash. */
    private fun grounds(
        tint: Int,
        plain: List<Int>,
    ) = plain + plain.map { WCAG.blend(tint, over = it, opacity = DSTint.washOpacity) }

    @Test
    fun `given the tints, when listing them, then the rule has some to run on`() {
        // Which tints they are is the Swift export's check (ContractDesignTokensTests): a new one needs nothing here.
        assertTrue(DSTint.all.isNotEmpty())
    }

    @Test
    fun `given each tint in light mode, when text on a ground or its own wash, then it reaches AA`() {
        for (tint in tints) {
            for (ground in grounds(tint.light, lightGrounds)) {
                assertTrue(WCAG.contrast(tint.light, ground) >= WCAG.SMALL_TEXT, "${hex(tint.light)} on ${hex(ground)}")
            }
        }
    }

    @Test
    fun `given each tint in dark mode, when text on a ground or its own wash, then it reaches AA`() {
        for (tint in tints) {
            for (ground in grounds(tint.dark, darkGrounds)) {
                assertTrue(WCAG.contrast(tint.dark, ground) >= WCAG.SMALL_TEXT, "${hex(tint.dark)} on ${hex(ground)}")
            }
        }
    }

    @Test
    fun `given each tint as a fill, when onTint is drawn on it, then it reaches AA in both modes`() {
        for (tint in tints) {
            assertTrue(WCAG.contrast(DSTint.onTint.light, tint.light) >= WCAG.SMALL_TEXT, "light ${hex(tint.light)}")
            assertTrue(WCAG.contrast(DSTint.onTint.dark, tint.dark) >= WCAG.SMALL_TEXT, "dark ${hex(tint.dark)}")
        }
    }

    @Test
    fun `given the accent as the app tint, when a white symbol is drawn on it, then it reaches 3 to 1 in both modes`() {
        assertTrue(WCAG.contrast(WHITE, DSTint.accent.light) >= SYMBOL)
        assertTrue(WCAG.contrast(WHITE, DSTint.accent.dark) >= SYMBOL)
    }

    @Test
    fun `given a skill's symbol half coloured in, when on its wash, then its pale part and its level both show`() {
        // On the surface, where the skills' panel draws them (ADR-0059 §2).
        val modes =
            listOf(DSTint.accent.light to DSGround.surface.light, DSTint.accent.dark to DSGround.surface.dark)
        for ((accent, surface) in modes) {
            val wash = WCAG.blend(accent, over = surface, opacity = DSTint.washOpacity)
            val ghost = WCAG.blend(accent, over = wash, opacity = DSTint.ghostOpacity)
            // The whole shape shows on the circle, and the coloured part stands out from the pale part: 2:1 each.
            // 3:1 for one would leave the other under 2:1.
            assertTrue(WCAG.contrast(ghost, wash) >= GHOST, "pale ${hex(ghost)} on ${hex(wash)}")
            assertTrue(WCAG.contrast(accent, ghost) >= GHOST, "${hex(accent)} beside ${hex(ghost)}")
            assertTrue(WCAG.contrast(ghost, wash) * WCAG.contrast(accent, ghost) < GHOST * SYMBOL)
        }
    }

    private companion object {
        const val WHITE = 0xFFFFFF

        /** WCAG's non-text contrast, for a symbol the system draws. */
        const val SYMBOL = 3.0
        const val GHOST = 2.0
    }
}

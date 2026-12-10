package app.dadsaga.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** ADR-0092 §6: every Material colour role the theme sets reaches the rule of its pair, in all four appearances. */
class DSColorRoleContrastTests {
    @Test
    fun `given each text role on each ground it is drawn on, when measured, then it reaches AA in every appearance`() {
        for (appearance in DSAppearance.all) {
            for ((content, ground) in DSColorRolePairs.text) {
                val ratio = WCAG.contrast(content.rgb(appearance), ground.rgb(appearance))
                assertTrue(ratio >= WCAG.SMALL_TEXT, "$content on $ground in $appearance: $ratio")
            }
        }
    }

    @Test
    fun `given the outlines on each ground, when measured, then they reach 3 to 1 in every appearance`() {
        for (appearance in DSAppearance.all) {
            for ((outline, ground) in DSColorRolePairs.graphics) {
                val ratio = WCAG.contrast(outline.rgb(appearance), ground.rgb(appearance))
                assertTrue(ratio >= NON_TEXT, "$outline on $ground in $appearance: $ratio")
            }
        }
    }

    @Test
    fun `given every role, when listed, then it is in a pair or drawn against nothing`() {
        val paired = (DSColorRolePairs.text + DSColorRolePairs.graphics).flatMap { listOf(it.first, it.second) }
        val missing = DSColorRole.entries.toSet() - paired.toSet() - DSColorRolePairs.drawnAgainstNothing
        assertEquals(emptySet<DSColorRole>(), missing)
    }

    @Test
    fun `given a raised contrast, when the secondary roles resolve, then they draw the Increase Contrast value`() {
        for (isDark in listOf(false, true)) {
            val appearance = DSAppearance(isDark, isIncreasedContrast = true)
            val expected = DSText.secondaryIncreased.resolve(appearance)
            assertEquals(expected, DSColorRole.ON_SURFACE_VARIANT.rgb(appearance))
            assertEquals(expected, DSColorRole.OUTLINE.rgb(appearance))
        }
    }

    @Test
    fun `given the containers, when they resolve, then each is its tint washed over the surface ground`() {
        val appearance = DSAppearance(isDark = true, isIncreasedContrast = false)
        assertEquals(
            WCAG.blend(DSTint.accent.dark, DSGround.surface.dark, DSTint.washOpacity),
            DSColorRole.PRIMARY_CONTAINER.rgb(appearance),
        )
        assertEquals(
            WCAG.blend(DSTint.boss.dark, DSGround.surface.dark, DSTint.washOpacity),
            DSColorRole.ERROR_CONTAINER.rgb(appearance),
        )
    }

    private companion object {
        /** WCAG 1.4.11, non-text contrast. */
        const val NON_TEXT = 3.0
    }
}

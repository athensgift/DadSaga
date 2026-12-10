package app.dadsaga.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** ADR-0092 §3, §6: the scheme Material draws holds each role's token, and §5's type table of ADR-0086. */
class DSThemeTests {
    @Test
    fun `given each appearance, when its colour scheme is built, then every role holds its token`() {
        for (appearance in DSAppearance.all) {
            val scheme = appearance.colorScheme()
            for (role in DSColorRole.entries) {
                assertEquals(
                    hex(role.rgb(appearance)),
                    hex(scheme.color(role).toArgb() and RGB),
                    "$role in $appearance",
                )
                assertEquals(1f, scheme.color(role).alpha, "$role is opaque")
            }
        }
    }

    @Test
    fun `given the divider, when drawn, then it is the secondary text faded and the buttons' outline isn't`() {
        for (appearance in DSAppearance.all) {
            val outline = appearance.colorScheme().outlineVariant

            assertEquals(1f, outline.alpha, "$appearance")
            assertEquals(
                outline.copy(alpha = dividerOpacity(appearance)),
                DSColors.of(appearance).divider,
                "$appearance",
            )
        }
    }

    @Test
    fun `given ADR-0092's table, when each role resolves, then it is the token the table names`() {
        for (appearance in DSAppearance.all) {
            fun pair(p: ColorPair) = p.resolve(appearance)
            val secondary =
                pair(if (appearance.isIncreasedContrast) DSText.secondaryIncreased else DSText.secondary)
            val accentWash = WCAG.blend(pair(DSTint.accent), pair(DSGround.surface), DSTint.washOpacity)
            val expected =
                mapOf(
                    "BACKGROUND SURFACE SURFACE_DIM SURFACE_TINT" to pair(DSGround.background),
                    "SURFACE_VARIANT SURFACE_BRIGHT SURFACE_CONTAINER_LOWEST SURFACE_CONTAINER_LOW SURFACE_CONTAINER " +
                        "SURFACE_CONTAINER_HIGH SURFACE_CONTAINER_HIGHEST INVERSE_ON_SURFACE" to pair(DSGround.surface),
                    "ON_BACKGROUND ON_SURFACE INVERSE_SURFACE" to pair(DSText.primary),
                    "ON_SURFACE_VARIANT OUTLINE OUTLINE_VARIANT" to secondary,
                    "PRIMARY SECONDARY TERTIARY ON_PRIMARY_CONTAINER ON_SECONDARY_CONTAINER ON_TERTIARY_CONTAINER " +
                        "ON_PRIMARY_FIXED ON_PRIMARY_FIXED_VARIANT ON_SECONDARY_FIXED ON_SECONDARY_FIXED_VARIANT " +
                        "ON_TERTIARY_FIXED ON_TERTIARY_FIXED_VARIANT" to pair(DSTint.accent),
                    "ON_PRIMARY ON_SECONDARY ON_TERTIARY ON_ERROR" to pair(DSTint.onTint),
                    "PRIMARY_CONTAINER SECONDARY_CONTAINER TERTIARY_CONTAINER PRIMARY_FIXED PRIMARY_FIXED_DIM " +
                        "SECONDARY_FIXED SECONDARY_FIXED_DIM TERTIARY_FIXED TERTIARY_FIXED_DIM" to accentWash,
                    "ERROR ON_ERROR_CONTAINER" to pair(DSTint.boss),
                    "ERROR_CONTAINER" to WCAG.blend(pair(DSTint.boss), pair(DSGround.surface), DSTint.washOpacity),
                    "INVERSE_PRIMARY" to DSTint.accent.resolve(appearance.copy(isDark = !appearance.isDark)),
                    "SCRIM" to 0x000000,
                ).flatMap { (roles, rgb) -> roles.split(" ").map { DSColorRole.valueOf(it) to rgb } }
            assertEquals(DSColorRole.entries.toSet(), expected.map { it.first }.toSet(), "every role once")
            assertEquals(expected.size, DSColorRole.entries.size, "no role twice")
            for ((role, rgb) in expected) {
                assertEquals(hex(rgb), hex(role.rgb(appearance)), "$role in $appearance")
            }
        }
    }

    @Test
    fun `given iOS's text styles, when mapped, then each takes ADR-0086's Material role`() {
        val expected =
            mapOf(
                DSTextStyle.LARGE_TITLE to MaterialTypeRole.HEADLINE_LARGE,
                DSTextStyle.TITLE to MaterialTypeRole.HEADLINE_MEDIUM,
                DSTextStyle.TITLE2 to MaterialTypeRole.TITLE_LARGE,
                DSTextStyle.TITLE3 to MaterialTypeRole.TITLE_LARGE,
                DSTextStyle.HEADLINE to MaterialTypeRole.TITLE_MEDIUM,
                DSTextStyle.BODY to MaterialTypeRole.BODY_LARGE,
                DSTextStyle.CALLOUT to MaterialTypeRole.BODY_LARGE,
                DSTextStyle.SUBHEADLINE to MaterialTypeRole.BODY_MEDIUM,
                DSTextStyle.FOOTNOTE to MaterialTypeRole.BODY_SMALL,
                DSTextStyle.CAPTION to MaterialTypeRole.BODY_SMALL,
                DSTextStyle.CAPTION2 to MaterialTypeRole.LABEL_SMALL,
            )
        assertEquals(expected, DSTextStyle.entries.associateWith { it.materialRole })
    }

    @Test
    fun `given iOS's weights, when mapped, then they run from 100 to 900`() {
        assertEquals((1..9).map { it * 100 }, DSFontWeight.entries.map { it.weight })
        assertEquals(600, DSFontWeight.SEMIBOLD.weight)
    }

    @Test
    fun `given a token, when its style resolves, then it is its role's with the token's weight where it names one`() {
        val typography = Typography()
        assertEquals(typography.titleLarge.copy(fontWeight = FontWeight.Bold), DSFont.title.style(typography))
        assertEquals(typography.titleMedium, DSFont.headline.style(typography))
        assertEquals(
            typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            DSFont.badge.style(typography),
        )
    }

    @Test
    fun `given the system's contrast, when read, then only a value above the default raises it`() {
        assertFalse(isIncreased(-1f))
        assertFalse(isIncreased(0f))
        assertTrue(isIncreased(0.5f))
        assertTrue(isIncreased(1f))
    }

    @Suppress("CyclomaticComplexMethod") // One branch per role: the scheme's 48 getters, named once.
    private fun ColorScheme.color(role: DSColorRole): Color =
        when (role) {
            DSColorRole.PRIMARY -> primary
            DSColorRole.ON_PRIMARY -> onPrimary
            DSColorRole.PRIMARY_CONTAINER -> primaryContainer
            DSColorRole.ON_PRIMARY_CONTAINER -> onPrimaryContainer
            DSColorRole.INVERSE_PRIMARY -> inversePrimary
            DSColorRole.SECONDARY -> secondary
            DSColorRole.ON_SECONDARY -> onSecondary
            DSColorRole.SECONDARY_CONTAINER -> secondaryContainer
            DSColorRole.ON_SECONDARY_CONTAINER -> onSecondaryContainer
            DSColorRole.TERTIARY -> tertiary
            DSColorRole.ON_TERTIARY -> onTertiary
            DSColorRole.TERTIARY_CONTAINER -> tertiaryContainer
            DSColorRole.ON_TERTIARY_CONTAINER -> onTertiaryContainer
            DSColorRole.BACKGROUND -> background
            DSColorRole.ON_BACKGROUND -> onBackground
            DSColorRole.SURFACE -> surface
            DSColorRole.ON_SURFACE -> onSurface
            DSColorRole.SURFACE_VARIANT -> surfaceVariant
            DSColorRole.ON_SURFACE_VARIANT -> onSurfaceVariant
            DSColorRole.SURFACE_TINT -> surfaceTint
            DSColorRole.INVERSE_SURFACE -> inverseSurface
            DSColorRole.INVERSE_ON_SURFACE -> inverseOnSurface
            DSColorRole.ERROR -> error
            DSColorRole.ON_ERROR -> onError
            DSColorRole.ERROR_CONTAINER -> errorContainer
            DSColorRole.ON_ERROR_CONTAINER -> onErrorContainer
            DSColorRole.OUTLINE -> outline
            DSColorRole.OUTLINE_VARIANT -> outlineVariant
            DSColorRole.SCRIM -> scrim
            DSColorRole.SURFACE_BRIGHT -> surfaceBright
            DSColorRole.SURFACE_CONTAINER -> surfaceContainer
            DSColorRole.SURFACE_CONTAINER_HIGH -> surfaceContainerHigh
            DSColorRole.SURFACE_CONTAINER_HIGHEST -> surfaceContainerHighest
            DSColorRole.SURFACE_CONTAINER_LOW -> surfaceContainerLow
            DSColorRole.SURFACE_CONTAINER_LOWEST -> surfaceContainerLowest
            DSColorRole.SURFACE_DIM -> surfaceDim
            DSColorRole.PRIMARY_FIXED -> primaryFixed
            DSColorRole.PRIMARY_FIXED_DIM -> primaryFixedDim
            DSColorRole.ON_PRIMARY_FIXED -> onPrimaryFixed
            DSColorRole.ON_PRIMARY_FIXED_VARIANT -> onPrimaryFixedVariant
            DSColorRole.SECONDARY_FIXED -> secondaryFixed
            DSColorRole.SECONDARY_FIXED_DIM -> secondaryFixedDim
            DSColorRole.ON_SECONDARY_FIXED -> onSecondaryFixed
            DSColorRole.ON_SECONDARY_FIXED_VARIANT -> onSecondaryFixedVariant
            DSColorRole.TERTIARY_FIXED -> tertiaryFixed
            DSColorRole.TERTIARY_FIXED_DIM -> tertiaryFixedDim
            DSColorRole.ON_TERTIARY_FIXED -> onTertiaryFixed
            DSColorRole.ON_TERTIARY_FIXED_VARIANT -> onTertiaryFixedVariant
        }

    private companion object {
        const val RGB = 0xFFFFFF
    }
}

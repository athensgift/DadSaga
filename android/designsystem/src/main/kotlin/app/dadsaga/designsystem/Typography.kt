package app.dadsaga.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** The Material 3 type roles iOS's text styles draw as. */
enum class MaterialTypeRole {
    HEADLINE_LARGE,
    HEADLINE_MEDIUM,
    TITLE_LARGE,
    TITLE_MEDIUM,
    BODY_LARGE,
    BODY_MEDIUM,
    BODY_SMALL,
    LABEL_SMALL,
}

/**
 * The Material 3 role nearest the iOS style's size at the default text size: ADR-0086 §5's table. Sizes and line
 * heights are the role's, in sp, so the system's font size applies.
 */
val DSTextStyle.materialRole: MaterialTypeRole
    get() =
        when (this) {
            DSTextStyle.LARGE_TITLE -> MaterialTypeRole.HEADLINE_LARGE
            DSTextStyle.TITLE -> MaterialTypeRole.HEADLINE_MEDIUM
            DSTextStyle.TITLE2, DSTextStyle.TITLE3 -> MaterialTypeRole.TITLE_LARGE
            DSTextStyle.HEADLINE -> MaterialTypeRole.TITLE_MEDIUM
            DSTextStyle.BODY, DSTextStyle.CALLOUT -> MaterialTypeRole.BODY_LARGE
            DSTextStyle.SUBHEADLINE -> MaterialTypeRole.BODY_MEDIUM
            DSTextStyle.FOOTNOTE, DSTextStyle.CAPTION -> MaterialTypeRole.BODY_SMALL
            DSTextStyle.CAPTION2 -> MaterialTypeRole.LABEL_SMALL
        }

/** iOS's weight as a font weight, ultraLight 100 to black 900. */
val DSFontWeight.weight: Int
    get() = (ordinal + 1) * WEIGHT_STEP

private const val WEIGHT_STEP = 100

/** The role's style in [typography]. */
fun MaterialTypeRole.style(typography: Typography): TextStyle =
    when (this) {
        MaterialTypeRole.HEADLINE_LARGE -> typography.headlineLarge
        MaterialTypeRole.HEADLINE_MEDIUM -> typography.headlineMedium
        MaterialTypeRole.TITLE_LARGE -> typography.titleLarge
        MaterialTypeRole.TITLE_MEDIUM -> typography.titleMedium
        MaterialTypeRole.BODY_LARGE -> typography.bodyLarge
        MaterialTypeRole.BODY_MEDIUM -> typography.bodyMedium
        MaterialTypeRole.BODY_SMALL -> typography.bodySmall
        MaterialTypeRole.LABEL_SMALL -> typography.labelSmall
    }

/**
 * This token's style in [typography]: its text style's role, with the token's weight where it names one. `ROUNDED` has
 * no Android face and draws as the role's own family (ADR-0086 §5).
 */
fun DSFontSpec.style(typography: Typography): TextStyle {
    val role = textStyle.materialRole.style(typography)
    val family =
        when (design) {
            DSFontDesign.SERIF -> FontFamily.Serif
            DSFontDesign.MONOSPACED -> FontFamily.Monospace
            DSFontDesign.DEFAULT, DSFontDesign.ROUNDED, null -> role.fontFamily
        }
    return role.copy(fontWeight = weight?.let { FontWeight(it.weight) } ?: role.fontWeight, fontFamily = family)
}

/** This token's style in the theme's typography. */
val DSFontSpec.style: TextStyle
    @Composable
    @ReadOnlyComposable
    get() = style(MaterialTheme.typography)

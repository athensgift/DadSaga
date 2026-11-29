package app.dadsaga.designsystem

/**
 * A text role as iOS names it: a system text style, with the style's own weight and design where these are null.
 * What Android draws for each, a Material 3 role scaled with the font size, comes with the theme (ADR-0086 §5).
 */
data class DSFontSpec(
    val textStyle: DSTextStyle,
    val weight: DSFontWeight? = null,
    val design: DSFontDesign? = null,
)

/** iOS's text styles. */
enum class DSTextStyle {
    LARGE_TITLE,
    TITLE,
    TITLE2,
    TITLE3,
    HEADLINE,
    SUBHEADLINE,
    BODY,
    CALLOUT,
    FOOTNOTE,
    CAPTION,
    CAPTION2,
}

/** iOS's weights, lightest first. */
enum class DSFontWeight {
    ULTRA_LIGHT,
    THIN,
    LIGHT,
    REGULAR,
    MEDIUM,
    SEMIBOLD,
    BOLD,
    HEAVY,
    BLACK,
}

/** iOS's font designs. Android has no system rounded face: the theme draws `ROUNDED` as the default (ADR-0086 §5). */
enum class DSFontDesign {
    DEFAULT,
    SERIF,
    ROUNDED,
    MONOSPACED,
}

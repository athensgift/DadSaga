package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtColor
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.gradient
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.skin

/** The dad archetypes, iOS's `HeroAvatar.Style`. Each one is a look only. */
enum class HeroStyle {
    HERO,
    COOL,
    STRONG,
    SMART,
    CHEF,
    FIXER,
    ;

    /** The colour the rest of the UI uses for this hero (selection, highlights). Recorded in `palette.json`. */
    val tintInk: HeroInk
        get() =
            when (this) {
                HERO -> HeroInk.TEAL
                COOL -> HeroInk.PURPLE
                STRONG -> HeroInk.ORANGE
                SMART -> HeroInk.GREEN
                CHEF -> HeroInk.GOLD
                FIXER -> HeroInk.BLUE
            }

    /** Main garment: top and bottom of its gradient. */
    internal val fabric: ArtPaint
        get() =
            when (this) {
                HERO -> gradient(ink(HeroInk.TEAL), ink(HeroInk.TEAL_SHADE))
                COOL -> gradient(ink(HeroInk.PURPLE), ink(HeroInk.PURPLE_SHADE))
                STRONG, FIXER -> gradient(ink(HeroInk.ORANGE), ink(HeroInk.CAPE_SHADE))
                SMART -> gradient(ink(HeroInk.GREEN), ink(HeroInk.GREEN_SHADE))
                CHEF -> gradient(ink(HeroInk.CHEF), ink(HeroInk.CHEF_SHADE))
            }

    internal fun sleeve(skin: AvatarSkin): ArtPaint =
        when (this) {
            STRONG -> gradient(skin(skin, AvatarSkin.Part.BASE), skin(skin, AvatarSkin.Part.SHADE))
            SMART -> gradient(ink(HeroInk.CHEF), ink(HeroInk.CHEF_SHADE))
            else -> fabric
        }

    /** Glove, wristband, watch or cuff at the wrist. */
    internal val cuff: ArtColor
        get() =
            when (this) {
                HERO -> ink(HeroInk.GOLD)
                COOL -> ink(HeroInk.PURPLE_SHADE)
                STRONG -> ink(HeroInk.INK)
                SMART -> ink(HeroInk.STEEL)
                CHEF -> ink(HeroInk.CHEF_SHADE)
                FIXER -> ink(HeroInk.LEATHER)
            }

    internal val trousers: ArtColor
        get() =
            when (this) {
                HERO -> ink(HeroInk.TEAL_SHADE)
                FIXER -> ink(HeroInk.NAVY_SHADE)
                else -> ink(HeroInk.CLOTH)
            }

    internal val shoes: ArtColor
        get() =
            when (this) {
                HERO -> ink(HeroInk.GOLD)
                COOL -> ink(HeroInk.HIGHLIGHT)
                else -> ink(HeroInk.LEATHER)
            }

    /** Strong Dad is broader than the others. */
    internal val armWidth: Double get() = if (this == STRONG) STRONG_ARM else ARM

    internal val shoulderOffset: Double get() = if (this == STRONG) STRONG_SHOULDER else SHOULDER

    /** Whether the hero is drawn with glasses of his own: Cool Dad's shades, Smart Dad's round pair (ADR-0131 §8). */
    val hasOwnGlasses: Boolean get() = wornGlasses(HeroFeatures.Glasses.HEROS) != WornGlasses.NONE

    /**
     * What the dad chose wins over the hero's own pair (ADR-0131 §1). 1.0's two values keep 1.0's drawing: Smart Dad's
     * round pair, and Cool Dad's shades over any other.
     */
    internal fun wornGlasses(choice: HeroFeatures.Glasses): WornGlasses =
        when (choice) {
            HeroFeatures.Glasses.OFF -> {
                WornGlasses.NONE
            }

            HeroFeatures.Glasses.ROUND -> {
                WornGlasses.ROUND
            }

            HeroFeatures.Glasses.SQUARE -> {
                WornGlasses.SQUARE
            }

            HeroFeatures.Glasses.ROUND_UNDER_HEROS -> {
                if (this == COOL) WornGlasses.SHADES else WornGlasses.ROUND
            }

            HeroFeatures.Glasses.HEROS -> {
                when (this) {
                    COOL -> WornGlasses.SHADES
                    SMART -> WornGlasses.ROUND
                    HERO, STRONG, CHEF, FIXER -> WornGlasses.NONE
                }
            }
        }

    /**
     * The lower edge of the cap, the toque or the hard hat, which hair under it stays below; `null` without a hat.
     * Strong Dad's band goes across free hair.
     */
    @Suppress("MagicNumber") // iOS's design units, verbatim; the golden checks each.
    internal val hatEdge: Double?
        get() =
            when (this) {
                COOL -> -38.0
                CHEF -> -38.5
                FIXER -> -37.0
                HERO, STRONG, SMART -> null
            }

    private companion object {
        const val ARM = 11.0
        const val STRONG_ARM = 14.0
        const val SHOULDER = 25.0
        const val STRONG_SHOULDER = 28.0
    }
}

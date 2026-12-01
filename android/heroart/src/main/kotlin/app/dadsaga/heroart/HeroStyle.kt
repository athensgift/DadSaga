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

    /**
     * Where the archetype meets the dad's choice, the archetype wins: Smart Dad always wears his round glasses and
     * Cool Dad's shades cover any glasses.
     */
    internal fun wornGlasses(choice: HeroFeatures.Glasses): HeroFeatures.Glasses =
        when (this) {
            COOL -> HeroFeatures.Glasses.NONE
            SMART -> HeroFeatures.Glasses.ROUND
            else -> choice
        }

    private companion object {
        const val ARM = 11.0
        const val STRONG_ARM = 14.0
        const val SHOULDER = 25.0
        const val STRONG_SHOULDER = 28.0
    }
}

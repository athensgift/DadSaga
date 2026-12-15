package app.dadsaga.heroart

import app.dadsaga.designsystem.ColorPair

/**
 * The dad's own features: hair, its colour, beard and glasses (ADR-0044). [STANDARD] is how every dad was drawn before
 * he could choose.
 */
data class HeroFeatures(
    val hair: Hair = Hair.SHORT,
    val hairColor: HairColor = HairColor.BROWN,
    val beard: Beard = Beard.FULL,
    val glasses: Glasses = Glasses.HEROS,
) {
    enum class Hair { SHORT, CURLY, LONG, SHAVED, THINNING, AFRO, BRAIDS, BUN, PONYTAIL, SIDE_PART, TURBAN }

    enum class HairColor { BLACK, BROWN, DARK_BLOND, BLOND, RED, GREY, SALT_AND_PEPPER, WHITE }

    enum class Beard { NONE, SHORT, FULL, MOUSTACHE, GOATEE, STUBBLE, LONG }

    /** The dad's choice; what is drawn is `HeroStyle.wornGlasses` (ADR-0131 §1). */
    enum class Glasses {
        /** What the hero wears: the standard look. */
        HEROS,

        /** 1.0's round pair, under a hero's own shades. */
        ROUND_UNDER_HEROS,
        OFF,
        ROUND,
        SQUARE,
    }

    companion object {
        val STANDARD = HeroFeatures()
    }
}

/** What hair is painted with: a colour the dad chooses is one tone or a mix of two (ADR-0131 §7). */
internal enum class HairTone {
    BLACK,
    BROWN,
    DARK_BLOND,
    BLOND,
    RED,
    GREY,
    WHITE,
    ;

    /**
     * Fixed art colours, like the skin tones: black and brown are the two the avatars always had; the others read on
     * all five skin tones, white with a grey edge. Recorded in `contract/hero-art/palette.json`.
     */
    val pair: ColorPair
        get() =
            when (this) {
                BLACK -> ColorPair(light = 0x2B1E17, dark = 0x3A2A20)
                BROWN -> HeroInk.BEARD.pair
                DARK_BLOND -> ColorPair(light = 0x8A6838, dark = 0x8E6C3B)
                BLOND -> ColorPair(light = 0xC08F45, dark = 0xD0A055)
                RED -> ColorPair(light = 0xA0482A, dark = 0xB5573A)
                GREY -> ColorPair(light = 0x8C8C92, dark = 0xA3A3A9)
                WHITE -> ColorPair(light = 0xF1F1F3, dark = 0xF4F4F6)
            }
}

/** Where each tone of a hair colour goes; with [hair] alone, one tone throughout. */
internal data class HairTones(
    /** The hair and the quiff. */
    val hair: HairTone,
    /** The hair at the temples. */
    val temple: HairTone = hair,
    val brow: HairTone = hair,
    val beard: HairTone = hair,
    /** Hair that is only a shadow: a shaved head, stubble. */
    val shadow: HairTone = hair,
    /** Strands over the hair, and over the beard. */
    val hairStrand: HairTone? = null,
    val beardStrand: HairTone? = null,
    /** A thin edge around hair and beard that wouldn't stand out from the skin. */
    val edge: HairTone? = null,
)

internal val HeroFeatures.HairColor.tones: HairTones
    get() =
        when (this) {
            HeroFeatures.HairColor.BLACK -> {
                HairTones(HairTone.BLACK)
            }

            HeroFeatures.HairColor.BROWN -> {
                HairTones(HairTone.BROWN)
            }

            HeroFeatures.HairColor.DARK_BLOND -> {
                HairTones(HairTone.DARK_BLOND)
            }

            HeroFeatures.HairColor.BLOND -> {
                HairTones(HairTone.BLOND)
            }

            HeroFeatures.HairColor.RED -> {
                HairTones(HairTone.RED)
            }

            HeroFeatures.HairColor.GREY -> {
                HairTones(HairTone.GREY)
            }

            HeroFeatures.HairColor.SALT_AND_PEPPER -> {
                HairTones(
                    hair = HairTone.BLACK,
                    temple = HairTone.GREY,
                    brow = HairTone.BLACK,
                    beard = HairTone.GREY,
                    shadow = HairTone.GREY,
                    hairStrand = HairTone.GREY,
                    beardStrand = HairTone.BLACK,
                )
            }

            HeroFeatures.HairColor.WHITE -> {
                HairTones(
                    HairTone.WHITE,
                    brow = HairTone.GREY,
                    shadow = HairTone.GREY,
                    edge = HairTone.GREY,
                )
            }
        }

/** The glasses drawn, once the hero and the dad's choice have met. */
internal enum class WornGlasses { NONE, SHADES, ROUND, SQUARE }

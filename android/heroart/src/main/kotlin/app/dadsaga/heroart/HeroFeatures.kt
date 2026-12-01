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
    val glasses: Glasses = Glasses.NONE,
) {
    enum class Hair { SHORT, CURLY, LONG, SHAVED }

    /**
     * Hair, brows and beard. Fixed art colours, like the skin tones: black and brown are the two the avatars always
     * had; blond, red and grey read on all five skin tones. Recorded in `contract/hero-art/palette.json`.
     */
    enum class HairColor {
        BLACK,
        BROWN,
        BLOND,
        RED,
        GREY,
        ;

        val pair: ColorPair
            get() =
                when (this) {
                    BLACK -> ColorPair(light = 0x2B1E17, dark = 0x3A2A20)
                    BROWN -> HeroInk.BEARD.pair
                    BLOND -> ColorPair(light = 0xC08F45, dark = 0xD0A055)
                    RED -> ColorPair(light = 0xA0482A, dark = 0xB5573A)
                    GREY -> ColorPair(light = 0x8C8C92, dark = 0xA3A3A9)
                }
    }

    enum class Beard { NONE, SHORT, FULL }

    enum class Glasses { NONE, ROUND }

    companion object {
        val STANDARD = HeroFeatures()
    }
}

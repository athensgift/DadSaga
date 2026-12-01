package app.dadsaga.heroart

import app.dadsaga.designsystem.ColorPair

/**
 * Skin tones for every avatar (dad and children), light to deep: the same five-step scale emoji use. HeroArt's own
 * colours, the same in both appearances, recorded in `contract/hero-art/palette.json` (ADR-0093 §3).
 */
enum class AvatarSkin(
    /** The face and hands. */
    val basePair: ColorPair,
    /** The ears, nose and neck. */
    val shadePair: ColorPair,
) {
    LIGHT(
        basePair = ColorPair(light = 0xF7DCC4, dark = 0xF7DCC4),
        shadePair = ColorPair(light = 0xE8C0A0, dark = 0xE8C0A0),
    ),
    MEDIUM_LIGHT(
        basePair = ColorPair(light = 0xF2C9A0, dark = 0xF2C9A0),
        shadePair = ColorPair(light = 0xDFAE84, dark = 0xDFAE84),
    ),
    MEDIUM(
        basePair = ColorPair(light = 0xDBA77E, dark = 0xDBA77E),
        shadePair = ColorPair(light = 0xC48C62, dark = 0xC48C62),
    ),
    MEDIUM_DARK(
        basePair = ColorPair(light = 0xA9714A, dark = 0xA9714A),
        shadePair = ColorPair(light = 0x8E5A37, dark = 0x8E5A37),
    ),
    DARK(
        basePair = ColorPair(light = 0x6B4431, dark = 0x6B4431),
        shadePair = ColorPair(light = 0x543322, dark = 0x543322),
    ),
    ;

    enum class Part { BASE, SHADE }

    fun pair(part: Part): ColorPair =
        when (part) {
            Part.BASE -> basePair
            Part.SHADE -> shadePair
        }

    /** The hair colour that comes with this tone: the children's, and a dad drawn without features (ADR-0044). */
    val naturalHair: HeroFeatures.HairColor
        get() =
            when (this) {
                LIGHT, MEDIUM_LIGHT, MEDIUM -> HeroFeatures.HairColor.BROWN
                MEDIUM_DARK, DARK -> HeroFeatures.HairColor.BLACK
            }
}

package app.dadsaga.heroart

import app.dadsaga.designsystem.ColorPair

/** A child's age stage, iOS's `ChildAvatar.Stage`: each smaller and rounder the younger the child. */
enum class ChildStage {
    /** 0–11 months: sits, has a dummy. */
    BABY,

    /** 1–2 years: stands, holds a teddy. */
    TODDLER,

    /** 3–5 years. */
    PRESCHOOLER,

    /** 6 years and up: has a school backpack. */
    KID,
    ;

    /** A garment's colour and its shade. */
    internal enum class Clothes { BASE, SHADE }

    /** HeroArt's own colours, recorded in `contract/hero-art/palette.json` (ADR-0094 §2). */
    @Suppress("MagicNumber") // iOS's colours, verbatim; the palette replay checks each.
    internal fun clothesPair(part: Clothes): ColorPair =
        when (this) {
            BABY -> {
                when (part) {
                    Clothes.BASE -> ColorPair(light = 0xF4C95D, dark = 0xF6D47A)
                    Clothes.SHADE -> ColorPair(light = 0xD9A82E, dark = 0xD9A82E)
                }
            }

            TODDLER -> {
                when (part) {
                    Clothes.BASE -> ColorPair(light = 0x5B8DEF, dark = 0x7FA6F5)
                    Clothes.SHADE -> ColorPair(light = 0x3B66C4, dark = 0x5B82D6)
                }
            }

            PRESCHOOLER -> {
                when (part) {
                    Clothes.BASE -> ColorPair(light = 0x3FA56B, dark = 0x56C083)
                    Clothes.SHADE -> ColorPair(light = 0x2C7A4C, dark = 0x3F9663)
                }
            }

            KID -> {
                when (part) {
                    Clothes.BASE -> ColorPair(light = 0xF08A4B, dark = 0xF5A06A)
                    Clothes.SHADE -> ColorPair(light = 0xC9672C, dark = 0xD9804A)
                }
            }
        }
}

/** iOS's `ChildAvatar.Gender`: it changes the hair and accessories, not the clothes' colours. */
enum class ChildGender { BOY, GIRL }

/** iOS's `ChildAvatar.Traits`: changes earned by legendary moments, in Swift's order. */
enum class ChildTrait {
    /** The baby smiles instead of having a dummy. */
    SMILE,

    /** A first tooth shows in the smile. */
    TOOTH,

    /** A baby who has walked is drawn standing. */
    WALKS,

    /** From the first birthday on. */
    PARTY_HAT,
}

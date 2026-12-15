package app.dadsaga.heroart

/**
 * A child's own look (ADR-0131 §2), iOS's `ChildFeatures`: each part is the dad's choice, or `null`, which draws the
 * standard for the child's age and gender.
 */
data class ChildFeatures(
    val hair: Hair? = null,
    val hairColor: HairColor? = null,
    val accessory: Accessory? = null,
    val glasses: Glasses? = null,
) {
    enum class Hair {
        /** Little or none. */
        LITTLE,
        SHORT,
        CURLY,
        AFRO,
        LONG,
        PONYTAIL,
        PIGTAILS,
        BRAIDS,
        ;

        companion object {
            /** The styles a baby can wear; with another he is drawn with [SHORT]. */
            val OF_A_BABY = setOf(LITTLE, SHORT, CURLY)

            /** What a child wears until the dad chooses, by age and gender. */
            internal fun standard(
                stage: ChildStage,
                gender: ChildGender,
            ): Hair =
                when (stage) {
                    ChildStage.BABY -> LITTLE
                    ChildStage.TODDLER, ChildStage.PRESCHOOLER -> if (gender == ChildGender.BOY) SHORT else PIGTAILS
                    ChildStage.KID -> if (gender == ChildGender.BOY) SHORT else PONYTAIL
                }
        }
    }

    enum class HairColor { BLACK, BROWN, DARK_BLOND, BLOND, RED }

    /** [OFF] is the dad's choice of none. */
    enum class Accessory { OFF, BOW, CLIP, HEADBAND }

    enum class Glasses { ROUND, SQUARE }

    companion object {
        /** Nothing chosen. */
        val STANDARD = ChildFeatures()
    }
}

internal val ChildFeatures.HairColor.tone: HairTone
    get() =
        when (this) {
            ChildFeatures.HairColor.BLACK -> HairTone.BLACK
            ChildFeatures.HairColor.BROWN -> HairTone.BROWN
            ChildFeatures.HairColor.DARK_BLOND -> HairTone.DARK_BLOND
            ChildFeatures.HairColor.BLOND -> HairTone.BLOND
            ChildFeatures.HairColor.RED -> HairTone.RED
        }

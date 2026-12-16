package app.dadsaga.domain

/**
 * How a child looks, as the dad chose it (ADR-0131 §2). Each part stands alone; `null` is "not chosen", which draws the
 * standard for the child's age, gender and skin tone. Free to change at any time, for every child alike; never earned,
 * and nothing suggests changing it as the child grows (ADR-0006).
 */
data class ChildLook(
    val hair: Hair? = null,
    val hairColor: HairColor? = null,
    val accessory: Accessory? = null,
    val glasses: Glasses? = null,
) {
    enum class Hair(
        val rawValue: String,
    ) {
        /** Little or none. */
        LITTLE("little"),
        SHORT("short"),
        CURLY("curly"),
        AFRO("afro"),
        LONG("long"),
        PONYTAIL("ponytail"),
        PIGTAILS("pigtails"),
        BRAIDS("braids"),
    }

    enum class HairColor(
        val rawValue: String,
    ) {
        BLACK("black"),
        BROWN("brown"),
        DARK_BLOND("darkBlond"),
        BLOND("blond"),
        RED("red"),
    }

    /** What the hair wears. */
    enum class Accessory(
        val rawValue: String,
    ) {
        /** None, by the dad's choice: `null` is the standard one for the child's age and gender. */
        OFF("none"),
        BOW("bow"),
        CLIP("clip"),
        HEADBAND("headband"),
    }

    /** No value for none: a child wears no glasses until the dad chooses a pair. */
    enum class Glasses(
        val rawValue: String,
    ) {
        ROUND("round"),
        SQUARE("square"),
    }

    /** One of the four choices, named as the content names it. */
    enum class Part(
        val rawValue: String,
    ) {
        HAIR("childHair"),
        HAIR_COLOR("childHairColor"),
        ACCESSORY("childAccessory"),
        GLASSES("childGlasses"),
    }

    /** The option chosen for [part]; `null` when it isn't chosen, but for the glasses, whose "none" that is. */
    fun optionID(part: Part): String? =
        when (part) {
            Part.HAIR -> hair?.rawValue
            Part.HAIR_COLOR -> hairColor?.rawValue
            Part.ACCESSORY -> accessory?.rawValue
            Part.GLASSES -> glasses?.rawValue ?: NO_GLASSES
        }

    /**
     * This look with option [id] for [part], or with the part not chosen when [id] is `null`. The result is `null` when
     * [part] has no such option.
     */
    fun choosing(
        id: String?,
        part: Part,
    ): ChildLook? {
        if (id != null && id !in optionIDs(part)) return null
        return when (part) {
            Part.HAIR -> copy(hair = Hair.entries.firstOrNull { it.rawValue == id })
            Part.HAIR_COLOR -> copy(hairColor = HairColor.entries.firstOrNull { it.rawValue == id })
            Part.ACCESSORY -> copy(accessory = Accessory.entries.firstOrNull { it.rawValue == id })
            Part.GLASSES -> copy(glasses = Glasses.entries.firstOrNull { it.rawValue == id })
        }
    }

    companion object {
        /** The glasses' "none", stored as no value. */
        private const val NO_GLASSES = "none"

        /**
         * Every option of [part], for a child of any age. The content must list exactly these, in an order of its own.
         * "Not chosen" is the app's word and no option, but for the glasses, whose "none" it is.
         */
        fun optionIDs(part: Part): List<String> =
            when (part) {
                Part.HAIR -> Hair.entries.map { it.rawValue }
                Part.HAIR_COLOR -> HairColor.entries.map { it.rawValue }
                Part.ACCESSORY -> Accessory.entries.map { it.rawValue }
                Part.GLASSES -> listOf(NO_GLASSES) + Glasses.entries.map { it.rawValue }
            }
    }
}

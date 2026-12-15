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

    companion object {
        /**
         * Every option of [part], for a child of any age. The content must list exactly these, in an order of its own.
         * "Not chosen" is the app's word and no option, but for the glasses, whose "none" it is.
         */
        fun optionIDs(part: Part): List<String> =
            when (part) {
                Part.HAIR -> Hair.entries.map { it.rawValue }
                Part.HAIR_COLOR -> HairColor.entries.map { it.rawValue }
                Part.ACCESSORY -> Accessory.entries.map { it.rawValue }
                Part.GLASSES -> listOf("none") + Glasses.entries.map { it.rawValue }
            }
    }
}

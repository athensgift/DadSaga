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
}

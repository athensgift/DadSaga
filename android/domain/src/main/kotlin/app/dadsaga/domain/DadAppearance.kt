package app.dadsaga.domain

/**
 * How the dad himself looks: his hair, its colour, his beard and his glasses (ADR-0044). Free to change at any time;
 * never earned, locked or celebrated (ADR-0006).
 *
 * Each enum's order is the Swift core's: the content must list a part's options, and a check that names the first
 * missing one follows it.
 */
data class DadAppearance(
    val hair: Hair = Hair.SHORT,
    val hairColor: HairColor = HairColor.BROWN,
    val beard: Beard = Beard.FULL,
    val glasses: Glasses = Glasses.NONE,
) {
    enum class Hair(
        val rawValue: String,
    ) {
        SHORT("short"),
        CURLY("curly"),
        LONG("long"),
        SHAVED("shaved"),
    }

    enum class HairColor(
        val rawValue: String,
    ) {
        BLACK("black"),
        BROWN("brown"),
        BLOND("blond"),
        RED("red"),
        GREY("grey"),
    }

    enum class Beard(
        val rawValue: String,
    ) {
        NONE("none"),
        SHORT("short"),
        FULL("full"),
    }

    enum class Glasses(
        val rawValue: String,
    ) {
        NONE("none"),
        ROUND("round"),
    }

    /** One of the four choices, named as the content names it. */
    enum class Part(
        val rawValue: String,
    ) {
        HAIR("hair"),
        HAIR_COLOR("hairColor"),
        BEARD("beard"),
        GLASSES("glasses"),
        ;

        companion object {
            fun of(rawValue: String): Part? = entries.firstOrNull { it.rawValue == rawValue }
        }
    }

    companion object {
        /** The look before the dad chooses one: brown hair for the three lighter skin tones, black for the rest. */
        fun standard(skinTone: SkinTone): DadAppearance =
            when (skinTone) {
                SkinTone.LIGHT, SkinTone.MEDIUM_LIGHT, SkinTone.MEDIUM -> DadAppearance(hairColor = HairColor.BROWN)
                SkinTone.MEDIUM_DARK, SkinTone.DARK -> DadAppearance(hairColor = HairColor.BLACK)
            }

        /** Every option of [part], in the order the Domain knows them. The content must list exactly these. */
        fun optionIDs(part: Part): List<String> =
            when (part) {
                Part.HAIR -> Hair.entries.map { it.rawValue }
                Part.HAIR_COLOR -> HairColor.entries.map { it.rawValue }
                Part.BEARD -> Beard.entries.map { it.rawValue }
                Part.GLASSES -> Glasses.entries.map { it.rawValue }
            }
    }
}

/** The name of one look option, from the content. */
data class DadAppearanceOption(
    val part: DadAppearance.Part,
    val id: String,
    val title: LocalizedText,
)

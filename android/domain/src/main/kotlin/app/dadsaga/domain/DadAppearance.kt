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
    val glasses: Glasses = Glasses.HEROS,
) {
    enum class Hair(
        val rawValue: String,
    ) {
        SHORT("short"),
        CURLY("curly"),
        LONG("long"),
        SHAVED("shaved"),
        THINNING("thinning"),
        AFRO("afro"),
        BRAIDS("braids"),
        BUN("bun"),
        PONYTAIL("ponytail"),
        SIDE_PART("sidePart"),
        TURBAN("turban"),
    }

    enum class HairColor(
        val rawValue: String,
    ) {
        BLACK("black"),
        BROWN("brown"),
        DARK_BLOND("darkBlond"),
        BLOND("blond"),
        RED("red"),
        GREY("grey"),
        SALT_AND_PEPPER("saltAndPepper"),
        WHITE("white"),
    }

    enum class Beard(
        val rawValue: String,
    ) {
        NONE("none"),
        SHORT("short"),
        FULL("full"),
        MOUSTACHE("moustache"),
        GOATEE("goatee"),
        STUBBLE("stubble"),
        LONG("long"),
    }

    /** The stored values `none` and `round` are 1.0's, and keep what 1.0 drew for them (ADR-0131 §1). */
    enum class Glasses(
        val rawValue: String,
    ) {
        /** What the hero wears: Smart Dad's round pair, Cool Dad's shades, nothing on the others. The standard look. */
        HEROS("none"),

        /** 1.0's round pair, which Cool Dad's shades stay over. */
        ROUND_UNDER_HEROS("round"),

        /** None, on every hero. */
        OFF("off"),

        /** Round, in place of the hero's own. */
        ROUND("roundFrames"),

        /** Square, in place of the hero's own. */
        SQUARE("square"),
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

    /** The option chosen for [part]; one that isn't offered yet is in no list. */
    fun optionID(part: Part): String =
        when (part) {
            Part.HAIR -> hair.rawValue
            Part.HAIR_COLOR -> hairColor.rawValue
            Part.BEARD -> beard.rawValue
            Part.GLASSES -> glasses.rawValue
        }

    /** This look with option [id] for [part], or `null` when [part] offers no such option. */
    fun choosing(
        id: String,
        part: Part,
    ): DadAppearance? {
        if (id !in optionIDs(part)) return null
        return when (part) {
            Part.HAIR -> Hair.entries.firstOrNull { it.rawValue == id }?.let { copy(hair = it) }
            Part.HAIR_COLOR -> HairColor.entries.firstOrNull { it.rawValue == id }?.let { copy(hairColor = it) }
            Part.BEARD -> Beard.entries.firstOrNull { it.rawValue == id }?.let { copy(beard = it) }
            Part.GLASSES -> Glasses.entries.firstOrNull { it.rawValue == id }?.let { copy(glasses = it) }
        }
    }

    /**
     * This look on a dad whose skin tone changes from [from] to [to]: a hair colour that is still the old tone's
     * standard one follows the tone, as it did before the dad could choose; one he chose stays (ADR-0044 §1).
     */
    fun changingSkinTone(
        from: SkinTone,
        to: SkinTone,
    ): DadAppearance = if (hairColor == standard(from).hairColor) copy(hairColor = standard(to).hairColor) else this

    companion object {
        /** The look before the dad chooses one: brown hair for the three lighter skin tones, black for the rest. */
        fun standard(skinTone: SkinTone): DadAppearance =
            when (skinTone) {
                SkinTone.LIGHT, SkinTone.MEDIUM_LIGHT, SkinTone.MEDIUM -> DadAppearance(hairColor = HairColor.BROWN)
                SkinTone.MEDIUM_DARK, SkinTone.DARK -> DadAppearance(hairColor = HairColor.BLACK)
            }

        /**
         * Every option of [part] the dad is offered. The content must list exactly these. Until the new ones have their
         * names in the content, these are 1.0's (ADR-0131 §9).
         */
        fun optionIDs(part: Part): List<String> =
            when (part) {
                Part.HAIR -> listOf("short", "curly", "long", "shaved")
                Part.HAIR_COLOR -> listOf("black", "brown", "blond", "red", "grey")
                Part.BEARD -> listOf("none", "short", "full")
                Part.GLASSES -> listOf("none", "round")
            }
    }
}

/** The name of one look option, from the content. */
data class DadAppearanceOption(
    val part: DadAppearance.Part,
    val id: String,
    val title: LocalizedText,
)

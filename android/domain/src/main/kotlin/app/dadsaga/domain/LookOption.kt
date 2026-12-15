package app.dadsaga.domain

/** A part of a look that has options: one of the dad's, or one of a child's (ADR-0131 §3). */
sealed interface LookPart {
    /** As the content names it: "hair" is the dad's, "childHair" a child's. */
    val rawValue: String

    /** Every option of the part. The content must list exactly these, in an order of its own. */
    val optionIDs: List<String>

    data class Dad(
        val part: DadAppearance.Part,
    ) : LookPart {
        override val rawValue: String get() = part.rawValue
        override val optionIDs: List<String> get() = DadAppearance.optionIDs(part)
    }

    data class Child(
        val part: ChildLook.Part,
    ) : LookPart {
        override val rawValue: String get() = part.rawValue
        override val optionIDs: List<String> get() = ChildLook.optionIDs(part)
    }

    companion object {
        val entries: List<LookPart> = DadAppearance.Part.entries.map(::Dad) + ChildLook.Part.entries.map(::Child)

        /** The part the content names [rawValue], or `null` when there is none. */
        fun of(rawValue: String): LookPart? = entries.firstOrNull { it.rawValue == rawValue }
    }
}

/** The name of one look option, from the content. Its id is unique within its part only. */
data class LookOption(
    val part: LookPart,
    val id: String,
    val title: LocalizedText,
)

package app.dadsaga.domain

/** What the hero wears in one gear slot (one per skill). */
sealed interface OutfitChoice {
    /** The best item earned so far; changes by itself as the dad earns more. The default. */
    data object Automatic : OutfitChoice

    /** Nothing in this slot. */
    data object Hidden : OutfitChoice

    /** A specific earned item, by id. */
    data class Item(
        val id: String,
    ) : OutfitChoice
}

/** The dad's choices in the wardrobe. Slots without a choice are automatic. */
data class Outfit(
    val choices: Map<Skill, OutfitChoice> = emptyMap(),
) {
    fun choice(skill: Skill): OutfitChoice = choices[skill] ?: OutfitChoice.Automatic
}

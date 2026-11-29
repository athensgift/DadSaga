package app.dadsaga.domain

/**
 * Something the hero carries, e.g. a coffee mug. A title brings it (ADR-0055 §4); once had, it is never taken away
 * (ADR-0006, ADR-0048).
 */
data class GearItem(
    override val id: String,
    /** Its slot on the hero (ADR-0014) and its section in the wardrobe. It unlocks nothing. */
    val skill: Skill,
    /** Which drawing the avatar uses. Unknown looks are simply not drawn. */
    val look: String,
    val title: LocalizedText,
    /** Ids it had before a rename (ADR-0048 §5). */
    override val formerIDs: List<String> = emptyList(),
) : ContentItem

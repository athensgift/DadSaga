package app.dadsaga.domain

/**
 * What the dad has become, e.g. "Steady hands" (ADR-0055). A title needs both a number of cards done and total XP, so
 * one early boss can't skip titles. It may bring gear for the hero. Titles are content, never code (ADR-0005).
 */
data class DadTitle(
    override val id: String,
    /**
     * The first title is 0, and orders run 0, 1, 2… with no gap; a higher order is a higher title. It is also the
     * dad's level, shown beside the title on home (ADR-0059 §1), so a shipped title keeps its order for good.
     */
    val order: Int,
    /** Counted timeline entries needed: a quest every time, a boss or a first once per child. */
    val minCards: Int,
    /** Total XP needed. */
    val minXP: Int,
    /** The gear items it brings, by id. */
    val gearIDs: List<String> = emptyList(),
    val name: LocalizedText,
    /** Ids it had before a rename (ADR-0048 §5). */
    override val formerIDs: List<String> = emptyList(),
) : ContentItem

package app.dadsaga.domain

/** The dad's RPG class. Purely an identity and a look: no class is stronger than another. */
data class HeroClass(
    override val id: String,
    val order: Int,
    val title: LocalizedText,
    val tagline: LocalizedText,
    /** Which drawing the avatar uses. An unknown look is drawn as Super Dad. */
    val look: String,
    /** Ids it had before a rename (ADR-0048 §5). */
    override val formerIDs: List<String> = emptyList(),
) : ContentItem

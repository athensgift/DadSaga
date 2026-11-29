package app.dadsaga.domain

/** A "legendary moment" in the child's life. Celebrated when it happens, never expected by a date. */
data class FirstMoment(
    override val id: String,
    val order: Int,
    val emoji: String,
    val title: LocalizedText,
    /** XP for the dad for capturing the moment. */
    val xp: Int,
    /** Visual change unlocked on the child's companion (e.g. "walk"), if any. */
    val companionTrait: String?,
    /**
     * A first before the birth, such as the day he found out (ADR-0053 §3): offered before the birth, and datable on
     * any day up to today.
     */
    val isBeforeBirth: Boolean = false,
    /** A shipped first that is never offered again; it stays for the moments already captured (ADR-0053 §6). */
    val isRetired: Boolean = false,
    /** Ids it had before a rename (ADR-0048 §5). */
    override val formerIDs: List<String> = emptyList(),
) : ContentItem

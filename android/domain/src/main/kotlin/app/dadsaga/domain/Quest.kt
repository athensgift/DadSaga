package app.dadsaga.domain

/** Something the dad does in real life. XP rewards the dad's action. */
data class Quest(
    override val id: String,
    val worldID: String,
    val title: LocalizedText,
    val description: LocalizedText,
    val skill: Skill,
    val xp: Int,
    val minAgeMonths: Int,
    /** How to do it well, when the card needs more than its title. */
    val tip: QuestTip? = null,
    /** Also shown in every later world (ADR-0020): needs that do not belong to one age. */
    val isEvergreen: Boolean = false,
    /** Offered only to a family where every one of these holds (ADR-0053 §4). Empty: every family. */
    val onlyFor: Set<Audience> = emptySet(),
    /** A shipped card that is never offered again; it stays for what the dad already did with it (ADR-0053 §6). */
    val isRetired: Boolean = false,
    /**
     * Whether it may be the weekly quest. A card that only fits some homes or some days stays on the map and on home,
     * and is never the week's one suggestion (ADR-0082 §2).
     */
    val isWeekly: Boolean = true,
    /** Ids it had before a rename (ADR-0048 §5). */
    override val formerIDs: List<String> = emptyList(),
) : ContentItem

/**
 * A short, practical "how to" on a quest. Medical tips end with a fixed "does not replace a doctor's advice" line in
 * the app.
 */
data class QuestTip(
    val title: LocalizedText,
    val steps: List<LocalizedText>,
    val isMedical: Boolean = false,
)

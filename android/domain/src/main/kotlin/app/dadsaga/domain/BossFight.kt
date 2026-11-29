package app.dadsaga.domain

/** A real-life challenge (first fever, sleep regression…) with a short survival guide. */
data class BossFight(
    override val id: String,
    val worldID: String,
    val title: LocalizedText,
    val intro: LocalizedText,
    val guide: List<LocalizedText>,
    val badge: LocalizedText,
    val skill: Skill,
    val xp: Int,
    val minAgeMonths: Int,
    /** Offered only to a family where every one of these holds (ADR-0053 §4). Empty: every family. */
    val onlyFor: Set<Audience> = emptySet(),
    /** For when life changes (a move, two homes, a loss): home keeps it in a closed row of its own (ADR-0053 §5). */
    val isSituational: Boolean = false,
    /** Also shown in every later world, like an evergreen quest; counted only in its own world (ADR-0053 §5). */
    val isEvergreen: Boolean = false,
    /** Ids it had before a rename (ADR-0048 §5). */
    override val formerIDs: List<String> = emptyList(),
) : ContentItem

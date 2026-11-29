package app.dadsaga.domain

/**
 * A themed stage of childhood. The child's real age makes it the current world, never performance; any world can be
 * opened at any time (ADR-0061 §3).
 */
data class World(
    override val id: String,
    val order: Int,
    val title: LocalizedText,
    val tagline: LocalizedText,
    /** The ages it is for: the time before birth, or a range of months. */
    val span: WorldSpan,
    /** Ids it had before a rename (ADR-0048 §5). */
    override val formerIDs: List<String> = emptyList(),
) : ContentItem {
    /** Whether the world is before birth (ADR-0053 §2). */
    val isBeforeBirth: Boolean get() = span == WorldSpan.BeforeBirth
}

/** The ages a world is for (ADR-0053 §2). */
sealed interface WorldSpan {
    /** Whether a child of this age has reached the world. */
    fun isReached(age: ChildAge): Boolean =
        when (this) {
            BeforeBirth -> true
            is Months -> age.months?.let { min <= it } ?: false
        }

    /** The time before the birth. Reached at every age: the current world before the birth, a visited one after it. */
    data object BeforeBirth : WorldSpan

    /** From [min] completed months; [max] is the last month in it, `null` for open-ended. */
    data class Months(
        val min: Int,
        val max: Int?,
    ) : WorldSpan
}

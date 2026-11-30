package app.dadsaga.domain

import java.time.Instant

/**
 * A copy of the saga: what a file the dad exports holds, and what importing it brings back (ADR-0057 §2). The phone's
 * own settings (appearance, haptics, the reminder, the film sheet's choices) are not in it.
 */
data class SagaCopy(
    val saga: StoredSaga,
    /** The film offers the dad answered (ADR-0037 §5), so a restored saga doesn't offer them again. */
    val answeredOccasionIDs: Set<String>,
    /** When the copy was made, shown before it replaces anything. */
    val madeAt: Instant,
)

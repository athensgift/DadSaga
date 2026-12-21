package app.dadsaga.application

import app.dadsaga.domain.DadProgress
import java.util.UUID

/** What recording something did to the dad's progress. */
data class ProgressChange(
    val before: DadProgress,
    val after: DadProgress,
    /** The event that was recorded, so the dad can undo it. `null` when nothing was recorded. */
    val eventID: UUID?,
)

/** Why recording, or changing an entry, is refused (the Swift core's `ProgressError`). */
sealed interface ProgressError {
    data class UnknownQuest(
        val questID: String,
    ) : ProgressError

    data class UnknownBoss(
        val bossID: String,
    ) : ProgressError

    /** No stored entry has that id: deleted meanwhile, or never there. */
    data object UnknownEvent : ProgressError

    /** More than `ProgressEvent.PHOTO_LIMIT` photos on one entry. */
    data object TooManyPhotos : ProgressError

    /** An edit kept a photo the entry doesn't have. */
    data object UnknownPhoto : ProgressError

    /** Recording before onboarding: there is no player to be the entry's author. */
    data object NoProfile : ProgressError

    /**
     * Changing an entry another parent recorded: each parent edits, undoes and deletes only their own (ADR-0065 §3.4).
     */
    data object NotYourEntry : ProgressError

    /** Dating a quest or a boss after today (by the day: a later hour of today is fine). */
    data object DateInFuture : ProgressError

    /** Dating a quest or a boss of after the birth before the child's birth day (ADR-0053 §3). */
    data object DateBeforeBirth : ProgressError
}

/** What a use case throws for a [ProgressError]: the error as a value that compares. */
class ProgressException(
    val error: ProgressError,
) : Exception(error.toString())

/**
 * A note and photos the dad may leave when he completes something. All optional; never asked for. Not a data class:
 * a generated `equals` would compare the photos' arrays by identity, and nothing compares journals.
 */
class JournalInput(
    val note: String? = null,
    /** In the dad's order; the first is the cover. At most `ProgressEvent.PHOTO_LIMIT`. */
    val photos: List<ByteArray> = emptyList(),
) {
    companion object {
        val EMPTY = JournalInput()
    }
}

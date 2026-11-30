package app.dadsaga.application

/**
 * Why a copy of the saga couldn't be made or read (ADR-0057 §8, ADR-0090 §6). The use cases that make and restore a
 * copy (2.3b) turn each into one calm sentence and add the errors of the copy's file.
 */
sealed interface SagaCopyError {
    /** The file isn't a copy of the saga at all. */
    data object NotACopy : SagaCopyError

    /** The file ends before the copy does: it didn't finish saving or sending. */
    data object Incomplete : SagaCopyError

    /** The file is a copy, but something in it was changed or can't be what the app writes. */
    data object Damaged : SagaCopyError

    /** A newer version of the app made it: an update reads it. */
    data object NewerFormat : SagaCopyError

    /** The copy couldn't be written. */
    data object Failed : SagaCopyError
}

/** What the copy's writer and reader throw for a [SagaCopyError]: the error as a value that compares. */
class SagaCopyException(
    val error: SagaCopyError,
    detail: String? = null,
) : Exception(detail ?: error.toString())

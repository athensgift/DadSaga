package app.dadsaga.application

import kotlin.coroutines.cancellation.CancellationException

/**
 * Why a copy of the saga couldn't be made or read (ADR-0057 §8, ADR-0090 §6, ADR-0091). Each has its own calm sentence
 * on the screen that shows it (2.9b).
 */
sealed interface SagaCopyError {
    /** There is no saga yet. */
    data object NothingToCopy : SagaCopyError

    /** The file isn't a copy of the saga at all. */
    data object NotACopy : SagaCopyError

    /** Made by DadSaga on an iPhone: the two apps' copies don't cross (ADR-0084 §4). */
    data object MadeOnIPhone : SagaCopyError

    /** The file ends before the copy does: it didn't finish saving or sending. */
    data object Incomplete : SagaCopyError

    /** The file is a copy, but something in it was changed or can't be what the app writes. */
    data object Damaged : SagaCopyError

    /** A newer version of the app made it: an update reads it. */
    data object NewerFormat : SagaCopyError

    /** The file couldn't be opened or read to its end, for example a cloud file while offline. */
    data object Unreadable : SagaCopyError

    /** The phone's storage filled while the copy was written or its photos stored. */
    data object NotEnoughSpace : SagaCopyError

    /** Something else failed. */
    data object Failed : SagaCopyError
}

/** What the copy's use cases, writer and reader throw for a [SagaCopyError]: the error as a value that compares. */
class SagaCopyException(
    val error: SagaCopyError,
    detail: String? = null,
    cause: Throwable? = null,
) : Exception(detail ?: error.toString(), cause)

/**
 * Swift's `SagaCopyError(error)`: a cancellation and a [SagaCopyException] as they are, anything else [SagaCopyError.Failed]
 * with it as the cause. A full disk is told apart where the file is written, in Data, which knows its errors.
 */
internal fun Throwable.asSagaCopyFailure(): Throwable =
    when (this) {
        is CancellationException, is SagaCopyException -> this
        else -> SagaCopyException(SagaCopyError.Failed, cause = this)
    }

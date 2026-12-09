package app.dadsaga.presentation.datatransfer

import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings

/**
 * Each failure of a copy in calm words, what happened and what to do (ADR-0109 §8): iOS's `DataTransferMessages`,
 * with Android's own sentences where iOS's name the iPhone or iCloud. iOS's `BackgroundTimeExpired` has no twin here:
 * the work runs in the process, and a kill is safe (ADR-0091 §7).
 */
object DataTransferMessages {
    /** Making or saving a copy: the saga is never touched by either, so it says so. */
    fun exportFailed(error: Throwable): LocalizedText {
        val reason =
            when (error.copyError()) {
                SagaCopyError.NothingToCopy -> Strings.theresNothingToExportYet
                SagaCopyError.NotEnoughSpace -> Strings.copyNotEnoughSpace
                else -> Strings.exportFailed
            }
        return LocalizedText.Joined(listOf(reason, Strings.yourSagaHasntChanged), separator = " ")
    }

    /** Importing: "Your saga hasn't changed." only where a saga was there to lose. */
    fun importFailed(
        error: Throwable,
        replacesSaga: Boolean,
    ): LocalizedText {
        val reason =
            when (error.copyError()) {
                SagaCopyError.NewerFormat -> Strings.copyFromNewerVersion
                SagaCopyError.NotACopy, SagaCopyError.Incomplete, SagaCopyError.Damaged -> Strings.copyIncomplete
                SagaCopyError.MadeOnIPhone -> Strings.copyMadeOnIphone
                SagaCopyError.Unreadable -> Strings.copyUnreadable
                SagaCopyError.NotEnoughSpace -> Strings.copyNotEnoughSpace
                SagaCopyError.NothingToCopy, SagaCopyError.Failed, null -> Strings.importFailed
            }
        return if (replacesSaga) {
            LocalizedText.Joined(
                listOf(reason, Strings.yourSagaHasntChanged),
                separator = " ",
            )
        } else {
            reason
        }
    }

    private fun Throwable.copyError(): SagaCopyError? = (this as? SagaCopyException)?.error
}

package app.dadsaga.presentation.datatransfer

import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.IOException

/**
 * Each failure's calm sentence (ADR-0109 §8): iOS's `DataTransferTests` messages, without `BackgroundTime`, with
 * Android's own sentences for the iPhone's copy, an unreadable file and a full phone.
 */
class DataTransferMessagesTests {
    private fun failure(error: SagaCopyError) = SagaCopyException(error)

    private fun unchanged(reason: LocalizedText) =
        LocalizedText.Joined(listOf(reason, Strings.yourSagaHasntChanged), " ")

    @Test
    fun `given each export failure, when shown, then its sentence and that the saga hasn't changed`() {
        assertEquals(
            unchanged(Strings.theresNothingToExportYet),
            DataTransferMessages.exportFailed(failure(SagaCopyError.NothingToCopy)),
        )
        assertEquals(
            unchanged(Strings.copyNotEnoughSpace),
            DataTransferMessages.exportFailed(failure(SagaCopyError.NotEnoughSpace)),
        )
        assertEquals(unchanged(Strings.exportFailed), DataTransferMessages.exportFailed(failure(SagaCopyError.Failed)))
        assertEquals(unchanged(Strings.exportFailed), DataTransferMessages.exportFailed(IOException("broken")))
    }

    @Test
    fun `given each import failure on the page, when shown, then its sentence and that the saga hasn't changed`() {
        val expected =
            mapOf(
                SagaCopyError.NewerFormat to Strings.copyFromNewerVersion,
                SagaCopyError.NotACopy to Strings.copyIncomplete,
                SagaCopyError.Incomplete to Strings.copyIncomplete,
                SagaCopyError.Damaged to Strings.copyIncomplete,
                SagaCopyError.MadeOnIPhone to Strings.copyMadeOnIphone,
                SagaCopyError.Unreadable to Strings.copyUnreadable,
                SagaCopyError.NotEnoughSpace to Strings.copyNotEnoughSpace,
                SagaCopyError.NothingToCopy to Strings.importFailed,
                SagaCopyError.Failed to Strings.importFailed,
            )
        expected.forEach { (error, reason) ->
            assertEquals(
                unchanged(reason),
                DataTransferMessages.importFailed(failure(error), replacesSaga = true),
                "$error",
            )
        }
    }

    @Test
    fun `given an import failure in onboarding, when shown, then only its sentence, with no saga to speak of`() {
        assertEquals(
            Strings.copyMadeOnIphone,
            DataTransferMessages.importFailed(failure(SagaCopyError.MadeOnIPhone), replacesSaga = false),
        )
        assertEquals(
            Strings.importFailed,
            DataTransferMessages.importFailed(IllegalStateException(), replacesSaga = false),
        )
    }
}

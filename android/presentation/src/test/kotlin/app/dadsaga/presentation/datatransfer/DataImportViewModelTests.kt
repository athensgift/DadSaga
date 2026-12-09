package app.dadsaga.presentation.datatransfer

import app.dadsaga.application.PickedFile
import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset

/** Importing a copy (ADR-0109 §8, §11): iOS's import cases of `DataTransferTests`, without `BackgroundTime`. */
@OptIn(ExperimentalCoroutinesApi::class)
class DataImportViewModelTests {
    private val restore = ScriptedRestore()
    private var imported = 0
    private var copiesDiscarded = 0
    private val picked = PickedFile("content://documents/document/7")

    private fun TestScope.importer(replacesSaga: Boolean = true) =
        DataImportViewModel(
            restore = restore,
            replacesSaga = replacesSaga,
            onImported = { imported += 1 },
            discardCopies = { copiesDiscarded += 1 },
            scope = childScope(),
            now = { MADE_AT },
            zone = { ZoneOffset.UTC },
        )

    private val madeLine =
        Strings.madeOn(
            LocalizedText.DateTime(MADE_AT, ZoneOffset.UTC),
            LocalizedText.AndList(listOf(LocalizedText.Verbatim("Lena"), LocalizedText.Verbatim("Nikos"))),
        )

    @Test
    fun `given a saga, when a copy is picked, then it is read and the dad is asked, with what it replaces`() =
        runTest {
            val sut = importer()

            sut.picked(picked)
            runCurrent()

            assertEquals(
                DataImportState.Asking(DataImportQuestion(madeLine, Strings.copyImportReplaces)),
                sut.state.value,
            )
            assertTrue((sut.state.value as DataImportState.Asking).question.isDestructive)
            assertEquals(listOf(picked), restore.opened)
        }

    @Test
    fun `given onboarding, when a copy is picked, then the question says nothing of a saga to replace`() =
        runTest {
            val sut = importer(replacesSaga = false)

            sut.picked(picked)
            runCurrent()

            assertEquals(DataImportState.Asking(DataImportQuestion(madeLine, replaces = null)), sut.state.value)
            assertEquals(Strings.importExplainer, sut.explanation)
        }

    @Test
    fun `given the question, when the dad imports, then the saga is replaced, copies go, the root is told once`() =
        runTest {
            val sut = importer()
            sut.picked(picked)
            runCurrent()

            sut.confirm()
            sut.confirm()
            runCurrent()

            assertEquals(1, restore.restored.size)
            assertEquals(1, copiesDiscarded)
            assertEquals(1, imported)
            assertEquals(DataImportState.Ready, sut.state.value)
        }

    @Test
    fun `given the question, when the dad cancels, then what was read is let go and nothing is imported`() =
        runTest {
            val sut = importer()
            sut.picked(picked)
            runCurrent()

            sut.decline()
            runCurrent()

            assertEquals(1, restore.discarded.size)
            assertTrue(restore.restored.isEmpty())
            assertEquals(DataImportState.Ready, sut.state.value)
        }

    @Test
    fun `given a copy being read, when cancelled, then nothing shows and a second pick while it read was ignored`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            restore.openGate = gate
            val sut = importer()

            sut.picked(picked)
            runCurrent()
            assertEquals(DataImportState.Opening(0.5), sut.state.value)
            assertTrue(sut.isWorking)
            sut.picked(PickedFile("content://other"))
            sut.cancel()
            runCurrent()

            assertEquals(DataImportState.Ready, sut.state.value)
            assertEquals(listOf(picked), restore.opened)
        }

    @Test
    fun `given an iPhone's copy, when picked, then the calm sentence says so and that the saga hasn't changed`() =
        runTest {
            restore.openFails = SagaCopyException(SagaCopyError.MadeOnIPhone)
            val sut = importer()

            sut.picked(picked)
            runCurrent()

            assertEquals(
                DataImportState.Failed(DataTransferMessages.importFailed(restore.openFails!!, replacesSaga = true)),
                sut.state.value,
            )
        }

    @Test
    fun `given the restore fails, when importing, then the calm sentence shows and the root isn't told`() =
        runTest {
            restore.restoreFails = SagaCopyException(SagaCopyError.NotEnoughSpace)
            val sut = importer()
            sut.picked(picked)
            runCurrent()

            sut.confirm()
            runCurrent()

            assertTrue(sut.state.value is DataImportState.Failed)
            assertEquals(0, imported)
        }

    @Test
    fun `given the question open, when the page closes, then what was read is let go`() =
        runTest {
            val sut = importer()
            sut.picked(picked)
            runCurrent()

            sut.closed()
            runCurrent()

            assertEquals(DataImportState.Ready, sut.state.value)
            assertEquals(1, restore.discarded.size)
        }
}

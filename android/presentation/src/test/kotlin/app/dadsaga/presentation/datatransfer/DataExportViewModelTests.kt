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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * "Export and import" (ADR-0109 §8): iOS's export cases of `DataTransferTests`, without `BackgroundTime`, and
 * Android's saving through the file picker and the held tabs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DataExportViewModelTests {
    private val makeCopy = ScriptedMakeCopy()
    private val restore = ScriptedRestore()
    private val working = mutableListOf<Boolean>()
    private val document = PickedFile("content://documents/document/42")

    private fun TestScope.page(): DataExportViewModel {
        val scope = childScope()
        return DataExportViewModel(
            makeCopy,
            DataImportViewModel(restore, replacesSaga = true, onImported = {}, discardCopies = {}, scope = scope),
            onWorking = { working += it },
            scope = scope,
            now = { MADE_AT },
        ).also { runCurrent() }
    }

    private val exported =
        DataExportState.Exported(
            readyLine = Strings.yourCopyIsReady(LocalizedText.FileSize(412_400_000)),
            fileName = makeCopy.file.name,
        )

    @Test
    fun `given a saga, when making a copy, then it shows its progress, then the ready line with its size`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            makeCopy.makeGate = gate
            val sut = page()

            sut.export()
            runCurrent()
            assertEquals(DataExportState.Exporting(0.5), sut.state.value)
            gate.complete(Unit)
            runCurrent()

            assertEquals(exported, sut.state.value)
        }

    @Test
    fun `given a copy being made, when cancelled, then nothing shows`() =
        runTest {
            makeCopy.makeGate = CompletableDeferred()
            val sut = page()

            sut.export()
            runCurrent()
            sut.cancel()
            runCurrent()

            assertEquals(DataExportState.Ready, sut.state.value)
        }

    @Test
    fun `given nothing to copy, when making a copy, then the calm sentence shows`() =
        runTest {
            makeCopy.makeFails = SagaCopyException(SagaCopyError.NothingToCopy)
            val sut = page()

            sut.export()
            runCurrent()

            assertEquals(
                DataExportState.Failed(DataTransferMessages.exportFailed(makeCopy.makeFails!!)),
                sut.state.value,
            )
        }

    @Test
    fun `given a copy made, when saved to the picked document, then it says Saved and Save stays, to save it again`() =
        runTest {
            val sut = page()
            sut.export()
            runCurrent()

            sut.saveTo(document)
            runCurrent()

            assertEquals(exported.copy(saving = CopySaving.Saved), sut.state.value)
            assertEquals(listOf(document), makeCopy.saved)
        }

    @Test
    fun `given a full phone, when saving, then the calm sentence shows and the copy stays ready`() =
        runTest {
            makeCopy.saveFails = SagaCopyException(SagaCopyError.NotEnoughSpace)
            val sut = page()
            sut.export()
            runCurrent()

            sut.saveTo(document)
            runCurrent()

            assertEquals(
                exported.copy(saving = CopySaving.Failed(DataTransferMessages.exportFailed(makeCopy.saveFails!!))),
                sut.state.value,
            )
        }

    @Test
    fun `given the page, when a copy is made and saved, then the root holds the tabs while each works, and lets go`() =
        runTest {
            makeCopy.makeGate = CompletableDeferred()
            val sut = page()

            sut.export()
            runCurrent()
            assertTrue(sut.isWorking)
            makeCopy.makeGate?.complete(Unit)
            runCurrent()
            makeCopy.saveGate = CompletableDeferred()
            sut.saveTo(document)
            runCurrent()
            assertTrue(sut.isWorking)
            makeCopy.saveGate?.complete(Unit)
            runCurrent()

            assertFalse(sut.isWorking)
            assertEquals(listOf(true, false, true, false), working)
        }

    @Test
    fun `given a copy being made, when Make a copy is tapped again, then it is ignored`() =
        runTest {
            makeCopy.makeGate = CompletableDeferred()
            val sut = page()

            sut.export()
            runCurrent()
            sut.export()
            runCurrent()

            assertEquals(1, makeCopy.made)
        }

    @Test
    fun `given a copy being saved, when cancelled, then Save is offered again`() =
        runTest {
            val sut = page()
            sut.export()
            runCurrent()
            makeCopy.saveGate = CompletableDeferred()

            sut.saveTo(document)
            runCurrent()
            sut.cancel()
            runCurrent()

            assertEquals(exported, sut.state.value)
        }

    @Test
    fun `given the copy in the cache gone, when saving fails, then only Make a copy is offered`() =
        runTest {
            makeCopy.saveFails = SagaCopyException(SagaCopyError.Failed)
            val sut = page()
            sut.export()
            runCurrent()
            makeCopy.file.delete()

            sut.saveTo(document)
            runCurrent()

            assertTrue(sut.state.value is DataExportState.Failed)
        }

    @Test
    fun `given an import being read, when Make a copy is tapped, then it is ignored`() =
        runTest {
            restore.openGate = CompletableDeferred()
            val sut = page()
            sut.importer.picked(document)
            runCurrent()

            sut.export()
            runCurrent()

            assertEquals(0, makeCopy.made)
            assertEquals(DataExportState.Ready, sut.state.value)
        }

    @Test
    fun `given a copy made, when the page closes, then the copy in the cache is deleted and the tabs let go`() =
        runTest {
            val sut = page()
            sut.export()
            runCurrent()

            sut.closed()
            runCurrent()

            assertEquals(1, makeCopy.discards)
            assertEquals(DataExportState.Ready, sut.state.value)
            assertEquals(false, working.last())
        }
}

package app.dadsaga.presentation.onboarding

import app.dadsaga.application.PickedFile
import app.dadsaga.presentation.datatransfer.DataImportViewModel
import app.dadsaga.presentation.datatransfer.ScriptedRestore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

/** Onboarding's "Import data" (ADR-0109 §11), iOS's `MakeImport`: a sheet with the import, no saga to replace. */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingImportTests {
    private val restore = ScriptedRestore()
    private var imported = 0

    private fun TestScope.withImport(): OnboardingViewModel =
        OnboardingViewModel(
            loadCatalog = StubLoadCatalog(),
            saveProfile = SpySaveProfile(),
            onFinished = {},
            makeImport = { scope ->
                DataImportViewModel(restore, replacesSaga = false, { imported += 1 }, discardCopies = {}, scope = scope)
            },
            scope = childScope(),
        ).also { runCurrent() }

    @Test
    fun `given no import offered, when onboarding shows, then there is no Import data`() =
        runTest {
            assertFalse(onboarding().canImport)
        }

    @Test
    fun `given step 1, when Import data is tapped twice, then one sheet opens, kept across a new collector`() =
        runTest {
            val sut = withImport()

            sut.openImport()
            val sheet = sut.importer.value
            sut.openImport()

            assertNotNull(sheet)
            assertSame(sheet, sut.importer.value)
        }

    @Test
    fun `given the sheet reading a copy, when it is dismissed, then it stays until the read ends`() =
        runTest {
            restore.openGate = CompletableDeferred()
            val sut = withImport()
            sut.openImport()
            val sheet = checkNotNull(sut.importer.value)

            sheet.picked(PickedFile("content://documents/document/7"))
            runCurrent()
            sut.closeImport()
            assertSame(sheet, sut.importer.value)

            restore.openGate?.complete(Unit)
            runCurrent()
            sut.closeImport()
            runCurrent()

            assertNull(sut.importer.value)
            assertEquals(1, restore.discarded.size)
        }

    @Test
    fun `given the question in the sheet, when the dad imports, then the root is told`() =
        runTest {
            val sut = withImport()
            sut.openImport()
            val sheet = checkNotNull(sut.importer.value)
            sheet.picked(PickedFile("content://documents/document/7"))
            runCurrent()

            sheet.confirm()
            runCurrent()

            assertEquals(1, imported)
        }
}

package app.dadsaga.presentation.datatransfer

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.MadeSagaCopy
import app.dadsaga.application.MakeSagaCopyUseCase
import app.dadsaga.application.OpenedSagaCopy
import app.dadsaga.application.PickedFile
import app.dadsaga.application.RestoreSagaUseCase
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.ZoneOffset

/**
 * "Export and import" in each state (ADR-0109 §8), with a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class DataExportScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val calls = mutableListOf<String>()

    private val actions =
        DataTransferActions(
            makeCopy = { calls += "make" },
            save = { calls += "save" },
            cancelExport = { calls += "cancel export" },
            chooseCopy = { calls += "choose" },
            cancelImport = { calls += "cancel import" },
            confirmImport = { calls += "import" },
            declineImport = { calls += "decline" },
        )

    private fun show(
        export: DataExportState = DataExportState.Ready,
        import: DataImportState = DataImportState.Ready,
    ) {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                DataExportScreen(export, import, Strings.copyImportExplainer, actions, onBack = { calls += "back" })
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun givenReady_whenMakingACopyAndChoosingOne_thenBothAreAsked() {
        show()
        rule.onNodeWithText(Strings.makeACopy.string()).performClick()
        rule.onNodeWithText(Strings.chooseACopy.string()).performScrollTo().performClick()
        assertEquals(listOf("make", "choose"), calls)
    }

    @Test
    fun givenACopyBeingMade_whenShown_thenItsProgressAndCancel_andBackAndTheImportAreDisabled() {
        show(export = DataExportState.Exporting(0.4))
        rule.onNodeWithText(Strings.makingYourCopy.string()).assertIsDisplayed()
        rule.onNodeWithContentDescription(Strings.back.string()).assertIsNotEnabled()
        rule.onNodeWithText(Strings.chooseACopy.string()).performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText(Strings.cancel.string()).performClick()
        assertEquals(listOf("cancel export"), calls)
    }

    @Test
    fun givenACopyMade_whenSaving_thenTheReadyLineAndSave() {
        val ready = Strings.yourCopyIsReady(LocalizedText.FileSize(412_400_000))
        show(export = DataExportState.Exported(ready, "DadSaga.dadsaga-android", CopySaving.Saved))
        rule.onNodeWithText(ready.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.saved.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.save.string()).performClick()
        assertEquals(listOf("save"), calls)
    }

    @Test
    fun givenACopyRead_whenAsked_thenTheQuestionSaysWhatItReplaces_andCancelDeclines() {
        val made =
            Strings.madeOn(
                LocalizedText.DateTime(Instant.parse("2027-03-12T10:15:00Z"), ZoneOffset.UTC),
                LocalizedText.AndList(listOf(LocalizedText.Verbatim("Lena"))),
            )
        show(import = DataImportState.Asking(DataImportQuestion(made, Strings.copyImportReplaces)))
        rule.onNodeWithText(Strings.importThisCopy.string()).assertIsDisplayed()
        rule.onNodeWithText(made.string(), substring = true).assertIsDisplayed()
        rule.onNodeWithText(Strings.cancel.string()).performClick()
        rule.onNodeWithText(Strings.importAction.string()).performClick()
        assertEquals(listOf("decline", "import"), calls)
    }

    @Test
    fun givenACopyBeingMade_whenBackIsPressed_thenThePageStays_andOnceDoneBackCloses() {
        val gate = CompletableDeferred<Unit>()
        val makeCopy =
            object : MakeSagaCopyUseCase {
                override suspend fun execute(
                    date: Instant,
                    progress: (Double) -> Unit,
                ): MadeSagaCopy {
                    gate.await()
                    return MadeSagaCopy(File("/nowhere"), 1_000)
                }

                override suspend fun save(
                    made: MadeSagaCopy,
                    to: PickedFile,
                    progress: (Double) -> Unit,
                ) = error("Nothing is saved here.")

                override suspend fun discardCopies() = Unit
            }
        lateinit var model: DataExportViewModel
        rule.runOnUiThread {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            model =
                DataExportViewModel(
                    makeCopy,
                    DataImportViewModel(
                        NO_RESTORE,
                        replacesSaga = true,
                        onImported = {},
                        discardCopies = {},
                        scope = scope,
                    ),
                    onWorking = {},
                    scope = scope,
                )
        }
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                DataExportRoute(model, onBack = { calls += "back" })
            }
        }
        rule.runOnUiThread { model.export() }
        rule.waitForIdle()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(emptyList<String>(), calls)

        gate.complete(Unit)
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(listOf("back"), calls)
    }

    @Test
    fun givenAnImportUnderWay_whenShown_thenMakeACopyIsDisabled() {
        show(import = DataImportState.Importing)
        rule.onNodeWithText(Strings.importingYourSaga.string()).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(Strings.makeACopy.string()).assertIsNotEnabled()
    }

    private companion object {
        /** An import never reached. */
        val NO_RESTORE =
            object : RestoreSagaUseCase {
                override suspend fun open(
                    file: PickedFile,
                    progress: (Double) -> Unit,
                ): OpenedSagaCopy = error("No copy is opened here.")

                override suspend fun restore(
                    opened: OpenedSagaCopy,
                    date: Instant,
                ) = error("No copy is imported here.")

                override suspend fun discard(opened: OpenedSagaCopy) = Unit
            }
    }
}

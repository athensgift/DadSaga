package app.dadsaga.presentation.home

import android.graphics.Bitmap
import android.graphics.Color
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.EntryDateDraft
import app.dadsaga.presentation.shared.EntryDeletionPrompt
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.MomentPage
import app.dadsaga.presentation.shared.PhotoDraft
import app.dadsaga.presentation.shared.PhotoDrafts
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PickedPhoto
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/**
 * The firsts on home (ADR-0104 §1, §2, §5, §8, ADR-0101 §5): the "+", the grid, a first's page new and recorded, its
 * date row and caption, Back to the grid, the question before something is lost, Delete, and a card's cover, with
 * fixed states and a recorder. Run by hand on the emulator: `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class HomeMomentDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val resources = instrumentation.targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val actions = RecordingHomeActions()

    private fun show(
        sheet: HomeSheet?,
        isSaving: Boolean = false,
        moments: Moments? = null,
        photos: PhotoLoader = NoPhotos,
    ) {
        val content = HomeScreenDeviceTests.content().let { if (moments == null) it else it.copy(moments = moments) }
        val state = HomeViewState.Loaded(content, sheet = sheet, isSaving = isSaving)
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { HomeScreen(state, actions, photos) }
        }
        rule.waitForIdle()
    }

    /**
     * A sheet whose host steps as the view model does: Back on a new page and a close ask with something to lose,
     * Keep editing clears the question, Discard goes back to the grid or closes.
     */
    private fun showStateful(sheet: HomeSheet): MutableState<HomeViewState.Loaded> {
        val state = mutableStateOf(HomeViewState.Loaded(HomeScreenDeviceTests.content(), sheet = sheet))

        fun open() = state.value.sheet

        fun set(sheet: HomeSheet?) {
            state.value = state.value.copy(sheet = sheet)
        }
        val host =
            object : HomeActions by actions {
                override fun noteChanged(note: String) {
                    actions.noteChanged(note)
                    open()?.let { set(it.copy(journal = it.journal.withNote(note))) }
                }

                override fun backToFirsts() {
                    actions.backToFirsts()
                    val sheet = open() ?: return
                    set(if (sheet.hasUnsavedChanges) sheet.copy(discardAsk = DiscardAsk.BACK) else HomeSheet(grid()))
                }

                override fun dismissSheet() {
                    actions.dismissSheet()
                    val sheet = open() ?: return
                    set(if (sheet.hasUnsavedChanges) sheet.copy(discardAsk = DiscardAsk.CLOSE) else null)
                }

                override fun keepEditing() {
                    actions.keepEditing()
                    set(open()?.copy(discardAsk = null))
                }

                override fun discardChanges() {
                    actions.discardChanges()
                    set(if (open()?.discardAsk == DiscardAsk.BACK) HomeSheet(grid()) else null)
                }
            }
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { HomeScreen(state.value, host, NoPhotos) }
        }
        rule.waitForIdle()
        return state
    }

    @Test
    fun givenAFirstLeft_whenThePlusIsTapped_thenTheGridIsAsked() {
        show(null)

        scrollHomeTo(Strings.captureAMoment.string())
        rule.onNodeWithContentDescription(Strings.captureAMoment.string()).performClick()

        assertEquals(1, actions.capturesStarted)
    }

    @Test
    fun givenEveryFirstCaptured_whenShown_thenThereIsNoPlus() {
        show(null, moments = HomeScreenDeviceTests.content().moments.copy(canCapture = false))

        rule.onAllNodesWithContentDescription(Strings.captureAMoment.string()).assertCountEquals(0)
    }

    @Test
    fun givenNoFirstYet_whenThePromptIsTapped_thenTheGridIsAsked() {
        show(null, moments = Moments(0, emptyList(), Strings.firstsEmpty))

        scrollHomeTo(Strings.firstsEmpty.string())
        rule.onNodeWithText(Strings.firstsEmpty.string()).performClick()

        assertEquals(1, actions.capturesStarted)
    }

    @Test
    fun givenTheGrid_whenATileIsTapped_thenItsFirstIsPicked() {
        show(HomeSheet(grid()))

        rule.onNode(hasText(CHILD_NAME) and isHeading()).assertIsDisplayed()
        rule.onNodeWithContentDescription(Strings.close.string()).assertIsDisplayed()
        rule.onNodeWithText(FIRST).performClick()

        assertEquals(listOf(FIRST_ID), actions.firstsPicked)
    }

    @Test
    fun givenANewPage_whenShown_thenItGoesBackToTheChildWithNoDeleteNorXP() {
        show(HomeSheet(newPage()))

        rule.onNode(hasText(PAGE_TITLE) and isHeading()).assertIsDisplayed()
        rule.onNodeWithContentDescription(CHILD_NAME).performClick()
        assertEquals(1, actions.backs)
        rule.onAllNodesWithText(Strings.deleteMoment.string()).assertCountEquals(0)
        rule.onAllNodesWithText("XP", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun givenAnUntouchedNewPage_whenBackIsPressed_thenTheGridShowsWithoutAsking() {
        val state = showStateful(HomeSheet(newPage()))

        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()

        rule.onAllNodesWithText(Strings.discardChangesQuestion.string()).assertCountEquals(0)
        rule.onNodeWithText(FIRST).assertIsDisplayed()
        assertEquals(MomentStep.Choice::class, (state.value.sheet?.card as MomentCapture).step::class)
    }

    @Test
    fun givenANoteTyped_whenBackIsPressed_thenItAsksAndDiscardGoesToTheGrid() {
        showStateful(HomeSheet(newPage()))
        rule.onNode(hasSetTextAction()).performTextInput("Στο σαλόνι")
        // The field reports its text from a flow: Back means something only once the host has the note.
        rule.waitUntil(TIMEOUT) { actions.notes.lastOrNull() == "Στο σαλόνι" }
        rule.waitForIdle()

        backUntilAsked()
        assertEquals(1, actions.backs)
        rule.onAllNodesWithText(Strings.save.string()).assertCountEquals(1) // The page's own, not the question's.
        rule.onNodeWithText(Strings.keepEditing.string()).performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText(Strings.discardChangesQuestion.string()).assertCountEquals(0)
        rule.onNode(hasText(PAGE_TITLE) and isHeading()).assertIsDisplayed()

        backUntilAsked()
        rule.onNodeWithText(Strings.discard.string()).performClick()
        rule.waitForIdle()

        rule.onNodeWithText(FIRST).assertIsDisplayed()
    }

    @Test
    fun givenAPhotoLoading_whenShown_thenSaveWaits() {
        show(HomeSheet(newPage(), journal = JournalDraft(photos = PhotoDrafts().startLoading(1))))

        scrollSheetTo(Strings.save.string())
        rule.onNode(hasText(Strings.save.string()) and hasRole()).assertIsNotEnabled()
    }

    @Test
    fun givenADayChosen_whenOKIsTapped_thenTheDayIsSetWithNoCaption() {
        show(HomeSheet(newPage()))

        rule.onAllNodesWithText(Strings.dateFromYourPhoto.string()).assertCountEquals(0)
        scrollSheetTo(Strings.whenDidItHappen.string())
        rule.onNodeWithText(Strings.whenDidItHappen.string(), useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(Strings.ok.string()).performClick()
        rule.waitForIdle()

        assertEquals(listOf(OPENED_DAY), actions.days)
    }

    @Test
    fun givenAPhotoThatDatesThePage_whenShown_thenTheCaptionSaysSoAndIsSpokenWithTheDay() {
        val taken = PHOTO_DAY.atTime(9, 0).toInstant(ZoneOffset.UTC)
        val photo = PhotoDraft.picked(PickedPhoto(jpeg, taken), key = "picked-0")
        show(HomeSheet(newPage(), journal = JournalDraft(photos = PhotoDrafts(listOf(photo)))))

        val spoken = Strings.dateFromYourPhotoOn(LocalizedText.Day(PHOTO_DAY)).string()
        scrollSheetTo(spoken)
        rule.onNodeWithContentDescription(spoken).assertIsDisplayed()
    }

    @Test
    fun givenARecordedPage_whenDeleteIsConfirmed_thenTheFirstIsDeleted() {
        show(HomeSheet(recordedPage()))

        rule.onNodeWithContentDescription(Strings.close.string()).assertIsDisplayed()
        scrollSheetTo(Strings.deleteMoment.string())
        rule.onNodeWithText(Strings.deleteMoment.string()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(Strings.deleteFromTimelineQuestion.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.delete.string()).performClick()
        rule.waitForIdle()

        assertEquals(1, actions.momentDeletions)
    }

    @Test
    fun givenARecordedPageChanged_whenClosed_thenItAsksWithSave() {
        showStateful(HomeSheet(recordedPage(), journal = JournalDraft.saved("", emptyList()).withNote("Αλλιώς")))

        rule.onNodeWithContentDescription(Strings.close.string()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(Strings.discardChangesQuestion.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.keepEditing.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.discard.string()).assertIsDisplayed()
        rule
            // The question's Save, beside its Discard: the sheet is a dialog window too.
            .onNode(hasText(Strings.save.string()) and hasAnySibling(hasText(Strings.discard.string())))
            .assertIsEnabled()
            .performClick()
        rule.waitForIdle()

        assertEquals(1, actions.momentSaves)
    }

    @Test
    fun givenACardWithPhotos_whenTappedAndShown_thenItOpensItsPageAndItsPhotos() {
        val id = UUID.randomUUID()
        val card = MomentCard(id, Verbatim(MOMENT), Verbatim("5 Μαρ 2026"), listOf("a", "b"), Strings.photosCount(2))
        show(null, moments = Moments(1, listOf(card), Strings.firstsEmpty), photos = jpegs)

        scrollHomeTo(MOMENT)
        val node = rule.onNode(hasText(MOMENT) and hasStateDescription(Strings.photosCount(2).string()))
        node.performClick()
        assertEquals(listOf(id), actions.momentsEdited)

        node
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
            .single { it.label == Strings.showPhotos.string() }
            .action()
        rule.waitForIdle()
        val page = LocalizedText.Joined(listOf(Strings.photoOf(1, 2), Verbatim(MOMENT)), ", ").string()
        rule.onNode(hasContentDescription(page)).assertIsDisplayed()
    }

    /**
     * Back until the question shows, at most twice: with the note focused the keyboard may be up, and the first Back
     * only closes it, as on a phone.
     */
    private fun backUntilAsked() {
        val question = Strings.discardChangesQuestion.string()
        repeat(2) {
            if (rule.onAllNodesWithText(question).fetchSemanticsNodes().isNotEmpty()) return
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            rule.waitForIdle()
        }
        rule.onNodeWithText(question).assertIsDisplayed()
    }

    private fun hasRole() = SemanticsMatcher.keyIsDefined(SemanticsProperties.Role)

    private fun hasStateDescription(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    private fun scrollHomeTo(text: String) {
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text) or hasContentDescription(text))
    }

    /** The page's own column, not home's list under it. */
    private fun scrollSheetTo(text: String) {
        rule
            .onNode(hasScrollAction() and hasAnyDescendant(hasText(Strings.whenDidItHappen.string())))
            .performScrollToNode(hasText(text) or hasContentDescription(text))
    }

    private companion object {
        const val CHILD_NAME = "Ελένη"
        const val FIRST_ID = "first-steps"
        const val FIRST = "Πρώτα βήματα"
        const val PAGE_TITLE = "👣 Πρώτα βήματα"
        const val MOMENT = "👣 Πρώτο χαμόγελο"
        const val TIMEOUT = 5_000L
        val CHILD: UUID = UUID.randomUUID()
        val ZONE: ZoneOffset = ZoneOffset.UTC
        val OPENED_DAY: LocalDate = LocalDate.of(2026, 12, 6)
        val PHOTO_DAY: LocalDate = LocalDate.of(2026, 11, 20)
        val EARLIEST_DAY: LocalDate = LocalDate.of(2026, 6, 1)

        val jpeg: ByteArray =
            ByteArrayOutputStream()
                .also { out ->
                    Bitmap
                        .createBitmap(16, 12, Bitmap.Config.ARGB_8888)
                        .apply { eraseColor(Color.RED) }
                        .compress(Bitmap.CompressFormat.JPEG, 90, out)
                }.toByteArray()

        val jpegs: PhotoLoader = GetPhotoUseCase { _, _ -> jpeg }

        fun grid() =
            MomentCapture(
                "capture",
                CHILD,
                Verbatim(CHILD_NAME),
                MomentStep.Choice(listOf(MomentOption(FIRST_ID, "👣", Verbatim(FIRST)))),
            )

        fun details(entry: MomentEntry): MomentStep.Details {
            val opened = OPENED_DAY.atTime(12, 0).toInstant(ZONE)
            val earliest = EARLIEST_DAY.atStartOfDay().toInstant(ZONE)
            return MomentStep.Details(
                MomentPage(entry, Verbatim(PAGE_TITLE), "", emptyList(), EARLIEST_DAY, OPENED_DAY, ZONE),
                EntryDateDraft(opened, earliest..opened, photosMayDate = entry is MomentEntry.New),
            )
        }

        fun newPage() = grid().copy(step = details(MomentEntry.New(FIRST_ID)))

        fun recordedPage() =
            grid().copy(
                step = details(MomentEntry.Recorded(UUID.randomUUID(), EntryDeletionPrompt.of(false, false))),
            )
    }
}

package app.dadsaga.presentation.timeline

import androidx.activity.ComponentActivity
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.EntryDateDraft
import app.dadsaga.presentation.shared.EntryDateWindow
import app.dadsaga.presentation.shared.EntryDeletionPrompt
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.MomentDetails
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.MomentPage
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.pressBack
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/**
 * The timeline's list, rows, editor, questions and alert (ADR-0105 §5), with fixed states and a recorder. Run by hand
 * on the emulator: `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class TimelineScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val resources = instrumentation.targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val actions = RecordingTimelineActions()

    private fun show(
        state: TimelineViewState,
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) { TimelineScreen(state, actions, NoPhotos) }
            }
        }
        rule.waitForIdle()
    }

    /** An editor whose host asks as the view model does: a close with changes asks, Keep editing and Discard answer. */
    private fun showStateful(
        editor: TimelineEditor,
        isSaving: Boolean = false,
    ): MutableState<TimelineViewState.Loaded> {
        val state = mutableStateOf(TimelineViewState.Loaded(content(), editor = editor, isSaving = isSaving))
        val host =
            object : RecordingTimelineActions() {
                override fun dismissEditor() {
                    actions.dismissEditor()
                    val loaded = state.value
                    val open = loaded.editor ?: return
                    if (loaded.isSaving) return
                    state.value =
                        if (open.hasUnsavedChanges) {
                            loaded.copy(editor = open.copy(isAskingToDiscard = true))
                        } else {
                            loaded.copy(editor = null)
                        }
                }

                override fun keepEditing() {
                    actions.keepEditing()
                    state.value = state.value.copy(editor = state.value.editor?.copy(isAskingToDiscard = false))
                }

                override fun discardChanges() {
                    actions.discardChanges()
                    state.value = state.value.copy(editor = null)
                }

                override fun saveJournal() = actions.saveJournal()

                override fun setJournalDay(day: LocalDate) = actions.setJournalDay(day)
            }
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { TimelineScreen(state.value, host, NoPhotos) }
        }
        rule.waitForIdle()
        return state
    }

    @Test
    fun givenEntries_whenShown_thenTheTitleAndMonthsAreHeadings_andTheRowsShow() {
        show(TimelineViewState.Loaded(content()))

        rule.onNode(hasText(Strings.timeline.string()) and isHeading()).assertIsDisplayed()
        rule.onNode(hasText(NOVEMBER) and isHeading()).assertIsDisplayed()
        rule.onNodeWithText(QUEST_TITLE).assertIsDisplayed()
        rule.onNodeWithText(BOSS_TITLE).assertIsDisplayed()
        scrollTo(OCTOBER)
        rule.onNode(hasText(OCTOBER) and isHeading()).assertIsDisplayed()
        scrollTo(FIRST_TITLE)
        rule.onNodeWithText(FIRST_TITLE).assertIsDisplayed()
    }

    @Test
    fun givenSeveralChildren_whenAFilterIsTapped_thenItIsSelected() {
        show(TimelineViewState.Loaded(content(filters = true)))

        rule.onNodeWithText(Strings.all.string()).assertIsDisplayed()
        rule.onNodeWithText(CHILD_NAME).performClick()
        rule.waitForIdle()

        assertEquals(listOf<UUID?>(CHILD), actions.filters)
    }

    @Test
    fun givenOneChild_whenShown_thenNoFilter() {
        show(TimelineViewState.Loaded(content()))

        rule.onAllNodesWithText(Strings.all.string()).assertCountEquals(0)
    }

    @Test
    fun givenNoEntries_whenShown_thenItSaysNoMemoriesYet() {
        show(TimelineViewState.Loaded(TimelineContent(emptyList(), null, emptyList())))

        rule.onNode(hasText(Strings.noMemoriesYet.string()) and isHeading()).assertIsDisplayed()
        rule.onNodeWithText(Strings.timelineEmpty.string()).assertIsDisplayed()
    }

    @Test
    fun givenAFailedLoad_whenTryAgainIsTapped_thenItRetries() {
        show(TimelineViewState.Failed(Strings.theTimelineFailedToLoad, Strings.tryAgain))

        rule.onNodeWithText(Strings.theTimelineFailedToLoad.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.tryAgain.string()).performClick()

        assertEquals(1, actions.retries)
    }

    @Test
    fun givenARow_whenTapped_thenItsEditorIsAskedFor() {
        show(TimelineViewState.Loaded(content()))

        rule.onNodeWithText(QUEST_TITLE).performClick()

        assertEquals(listOf(QUEST), actions.edited)
    }

    @Test
    fun givenARowWithPhotos_whenTalkBackReadsIt_thenItsCountAndThreeActionsAreOffered() {
        show(TimelineViewState.Loaded(content()))

        val row = rule.onNode(hasText(QUEST_TITLE) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Role))
        val count = Strings.photosCount(2).string()
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, count))
        assertEquals(
            listOf(Strings.showPhotos.string(), Strings.noteAndPhotos.string(), Strings.delete.string()),
            customActions(row),
        )
        row.fetchSemanticsNode().config[SemanticsActions.CustomActions][2].action()

        assertEquals(listOf(QUEST), actions.deletionsAsked)
    }

    @Test
    fun givenARowWithoutPhotos_whenTalkBackReadsIt_thenNoteAndPhotosAndDeleteAreOffered() {
        show(TimelineViewState.Loaded(content()))

        val row = rule.onNode(hasText(BOSS_TITLE) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Role))
        assertEquals(listOf(Strings.noteAndPhotos.string(), Strings.delete.string()), customActions(row))
        row.fetchSemanticsNode().config[SemanticsActions.CustomActions][0].action()

        assertEquals(listOf(BOSS), actions.edited)
    }

    @Test
    fun givenARow_whenLongPressed_thenItsMenuOffersNoteAndPhotosAndDelete() {
        show(TimelineViewState.Loaded(content()))

        rule.onNodeWithText(BOSS_TITLE).performTouchInput { longClick() }
        rule.waitForIdle()
        rule.onNodeWithText(Strings.noteAndPhotos.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.delete.string()).performClick()
        rule.waitForIdle()

        assertEquals(listOf(BOSS), actions.deletionsAsked)
        rule.onAllNodesWithText(Strings.noteAndPhotos.string()).assertCountEquals(0)
    }

    @Test
    fun givenTheDeleteQuestion_whenDeleteIsTapped_thenTheEntryIsConfirmed_andCancelCancels() {
        val prompt = EntryDeletionPrompt.of(hasPhotos = true, hasNote = false)
        show(TimelineViewState.Loaded(content(), deletion = PendingDeletion(QUEST, prompt)))

        rule.onNodeWithText(prompt.title.string()).assertIsDisplayed()
        rule.onNodeWithText(prompt.message.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.cancel.string()).performClick()
        rule.onNodeWithText(Strings.delete.string()).performClick()

        assertEquals(1, actions.deletionsCancelled)
        assertEquals(listOf(QUEST), actions.deletionsConfirmed)
    }

    @Test
    fun givenADeletionThatFailed_whenOKIsTapped_thenTheAlertIsDismissed() {
        show(TimelineViewState.Loaded(content(), alert = Strings.deleteFailed))

        rule.onNodeWithText(Strings.deleteFailed.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.ok.string()).performClick()

        assertEquals(1, actions.alertsDismissed)
    }

    @Test
    fun givenAnOpenEditor_whenAFailureIsSet_thenItIsSaidInTheEditorNotAsAnAlert() {
        val editor = journalEditor().copy(error = Strings.saveFailed)
        show(TimelineViewState.Loaded(content(), editor = editor, alert = Strings.deleteFailed))

        rule.onAllNodesWithText(Strings.deleteFailed.string()).assertCountEquals(0)
        scrollEditorTo(Strings.saveFailed.string())
        rule.onNodeWithText(Strings.saveFailed.string()).assertExists()
    }

    @Test
    fun givenAQuestsEditor_whenShown_thenItsTitleNoteAndSaveShow_andSaveAndCloseAreRecorded() {
        show(TimelineViewState.Loaded(content(), editor = journalEditor()))

        rule.onNode(hasText(QUEST_TITLE) and isHeading()).assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextInput("Γέλασε")
        rule.waitForIdle()
        scrollEditorTo(Strings.save.string())
        rule
            .onNode(hasText(Strings.save.string()) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Role))
            .performClick()
        rule.onNodeWithContentDescription(Strings.close.string()).performClick()

        assertEquals("Γέλασε", actions.notes.last())
        assertEquals(1, actions.journalSaves)
        assertEquals(1, actions.dismissals)
    }

    @Test
    fun givenAFirstsEditor_whenShown_thenItIsTheFirstsPageWithItsDateAndDelete() {
        show(TimelineViewState.Loaded(content(), editor = momentEditor()))

        rule.onNode(hasText(FIRST_TITLE) and isHeading()).assertIsDisplayed()
        scrollEditorTo(Strings.whenDidItHappen.string())
        rule.onNodeWithText(Strings.whenDidItHappen.string()).assertExists()
        scrollEditorTo(Strings.deleteMoment.string())
        rule.onNodeWithText(Strings.deleteMoment.string()).assertExists()
    }

    @Test
    fun givenAnUnsavedNote_whenBackIsPressed_thenTheQuestionOffersSave_andSaveSavesTheJournal() {
        showStateful(journalEditor(note = "x"))

        rule.pressBack()
        rule.onNodeWithText(Strings.discardChangesQuestion.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.keepEditing.string()).assertIsDisplayed()
        // The question's Save: the sheet is a dialog window too, so the one beside Discard.
        val question = hasAnyDescendant(hasText(Strings.discard.string()))
        rule.onNode(hasText(Strings.save.string()) and hasAnyAncestor(question)).performClick()
        rule.waitForIdle()

        assertEquals(1, actions.keptEditing)
        assertEquals(1, actions.journalSaves)
    }

    @Test
    fun givenAnUnsavedNote_whenTheScrimIsTapped_thenTheQuestionShows_andDiscardCloses() {
        showStateful(journalEditor(note = "x"))

        val closeSheet = instrumentation.targetContext.getString(androidx.compose.ui.R.string.close_sheet)
        rule.onNode(hasContentDescription(closeSheet)).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.onNodeWithText(Strings.discardChangesQuestion.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.discard.string()).performClick()
        rule.waitForIdle()

        assertEquals(1, actions.discards)
        rule.onAllNodes(hasText(QUEST_TITLE) and isHeading()).assertCountEquals(0)
    }

    @Test
    fun givenNothingToLose_whenCloseIsTapped_thenTheEditorClosesWithoutAsking() {
        showStateful(journalEditor())

        rule.onNodeWithContentDescription(Strings.close.string()).performClick()
        rule.waitForIdle()

        rule.onAllNodesWithText(Strings.discardChangesQuestion.string()).assertCountEquals(0)
        rule.onAllNodes(hasText(QUEST_TITLE) and isHeading()).assertCountEquals(0)
    }

    @Test
    fun givenASaveUnderWay_whenBackIsPressed_thenNothingAsks_andCloseWaits() {
        showStateful(journalEditor(note = "x"), isSaving = true)

        rule.pressBack()

        assertEquals(0, actions.dismissals)
        rule.onAllNodesWithText(Strings.discardChangesQuestion.string()).assertCountEquals(0)
        rule.onNodeWithContentDescription(Strings.close.string()).assertIsNotEnabled()
    }

    @Test
    fun givenTheLargestText_whenScrolled_thenTheLastRowIsReached() {
        show(TimelineViewState.Loaded(content()), fontScale = 2f)
        scrollTo(FIRST_TITLE)
        rule.onNodeWithText(FIRST_TITLE).assertIsDisplayed()
    }

    @Test
    fun givenTheLargestText_whenTheEditorScrolls_thenSaveIsReached() {
        show(TimelineViewState.Loaded(content(), editor = journalEditor()), fontScale = 2f)
        scrollEditorTo(Strings.save.string())
        rule.onAllNodesWithText(Strings.save.string())[0].assertIsDisplayed()
    }

    @Test
    fun givenEntriesAndAnEditor_whenShown_thenNoTextSaysXp() {
        show(TimelineViewState.Loaded(content(filters = true), editor = journalEditor(note = "x")))

        rule.onAllNodesWithText("XP", substring = true, ignoreCase = true).assertCountEquals(0)
        rule.onAllNodes(hasContentDescription("XP", substring = true, ignoreCase = true)).assertCountEquals(0)
    }

    private fun scrollTo(text: String) {
        rule
            .onNode(hasScrollAction() and hasAnyDescendant(hasText(Strings.timeline.string())))
            .performScrollToNode(hasText(text))
    }

    private fun scrollEditorTo(text: String) {
        rule
            .onNode(hasScrollAction() and hasAnyDescendant(hasSetTextAction()))
            .performScrollToNode(hasText(text) or hasContentDescription(text))
    }

    private fun customActions(node: SemanticsNodeInteraction): List<String> =
        node.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }

    private fun content(filters: Boolean = false): TimelineContent =
        TimelineContent(
            filters =
                if (filters) {
                    listOf(TimelineFilter(null, Strings.all), TimelineFilter(CHILD, Verbatim(CHILD_NAME)))
                } else {
                    emptyList()
                },
            selectedFilter = null,
            sections =
                listOf(
                    TimelineSection(
                        "2026-11",
                        Verbatim(NOVEMBER),
                        listOf(
                            item(QUEST, TimelineItem.Kind.QUEST, QUEST_TITLE, CardSymbol.CARE, listOf("a", "b")),
                            item(BOSS, TimelineItem.Kind.BOSS, BOSS_TITLE, CardSymbol.BOSS),
                        ),
                    ),
                    TimelineSection(
                        "2026-10",
                        Verbatim(OCTOBER),
                        listOf(item(FIRST, TimelineItem.Kind.MOMENT, FIRST_TITLE, CardSymbol.STAR)),
                    ),
                ),
        )

    private fun item(
        id: UUID,
        kind: TimelineItem.Kind,
        title: String,
        symbol: CardSymbol,
        photos: List<String> = emptyList(),
    ) = TimelineItem(
        id,
        kind,
        Verbatim(title),
        Verbatim("3 Νοε · Γέλασε"),
        symbol,
        photos,
        if (photos.isEmpty()) null else Strings.photosCount(photos.size),
    )

    private fun journalEditor(note: String = ""): TimelineEditor {
        val saved = JournalDraft.saved("", emptyList())
        return TimelineEditor(
            EditorPage.Journal(
                QUEST,
                Verbatim(QUEST_TITLE),
                opened = DAY.atTime(12, 0).toInstant(ZoneOffset.UTC),
                openedDay = DAY,
                window = EntryDateWindow(DAY.minusMonths(3), DAY.plusDays(30)),
            ),
            saved.copy(note = note),
        )
    }

    private fun momentEditor(): TimelineEditor {
        val opened = DAY.atTime(12, 0).toInstant(ZoneOffset.UTC)
        val earliest = DAY.minusMonths(3).atStartOfDay().toInstant(ZoneOffset.UTC)
        val page =
            MomentPage(
                MomentEntry.Recorded(FIRST, EntryDeletionPrompt.of(hasPhotos = false, hasNote = false)),
                Verbatim(FIRST_TITLE),
                "",
                emptyList(),
                DAY.minusMonths(3),
                DAY,
                ZoneOffset.UTC,
            )
        val date = EntryDateDraft(opened, earliest..opened, photosMayDate = false)
        return TimelineEditor(EditorPage.Moment(MomentDetails(page, date)), JournalDraft.saved("", emptyList()))
    }

    private companion object {
        val QUEST: UUID = UUID.randomUUID()
        val BOSS: UUID = UUID.randomUUID()
        val FIRST: UUID = UUID.randomUUID()
        val CHILD: UUID = UUID.randomUUID()
        const val CHILD_NAME = "Ελένη"
        const val QUEST_TITLE = "Ο καναπές"
        const val BOSS_TITLE = "Οι κολικοί"
        const val FIRST_TITLE = "👣 Πρώτα βήματα"
        const val NOVEMBER = "Νοέμβριος 2026"
        const val OCTOBER = "Οκτώβριος 2026"
        val DAY: LocalDate = LocalDate.of(2026, 11, 3)

        /** A loader with no stored photo: every one reads as missing. */
        val NoPhotos: PhotoLoader = GetPhotoUseCase { _, _ -> null }
    }
}

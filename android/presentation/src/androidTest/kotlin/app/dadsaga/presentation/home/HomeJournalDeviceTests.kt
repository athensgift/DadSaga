package app.dadsaga.presentation.home

import android.graphics.Bitmap
import android.graphics.Color
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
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
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.LastJournal
import app.dadsaga.presentation.shared.PhotoDraft
import app.dadsaga.presentation.shared.PhotoDrafts
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PickedPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.UUID

/**
 * The note and photos on the quest and boss sheets (ADR-0103 §9), the last journal, the viewer (§12) and the question
 * before a close loses them (§10), with fixed states and a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class HomeJournalDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val resources = instrumentation.targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val actions = RecordingHomeActions()

    private fun show(
        sheet: HomeSheet,
        isSaving: Boolean = false,
        fontScale: Float = 1f,
        photos: PhotoLoader = NoPhotos,
    ) {
        val state = HomeViewState.Loaded(HomeScreenDeviceTests.content(), sheet = sheet, isSaving = isSaving)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) { HomeScreen(state, actions, photos) }
            }
        }
        rule.waitForIdle()
    }

    /**
     * A sheet whose host asks as the view model does: a close with something to lose sets the question, Keep editing
     * clears it, Discard closes.
     */
    private fun showStateful(
        sheet: HomeSheet,
        isSaving: Boolean = false,
    ): MutableState<HomeViewState.Loaded> {
        val state =
            mutableStateOf(HomeViewState.Loaded(HomeScreenDeviceTests.content(), sheet = sheet, isSaving = isSaving))
        val host =
            object : HomeActions by actions {
                override fun dismissSheet() {
                    actions.dismissSheet()
                    val loaded = state.value
                    val open = loaded.sheet ?: return
                    if (loaded.isSaving) return
                    state.value =
                        if (open.journal.hasUnsavedChanges) {
                            loaded.copy(
                                sheet = open.copy(discardAsk = DiscardAsk.CLOSE),
                            )
                        } else {
                            loaded.copy(sheet = null)
                        }
                }

                override fun keepEditing() {
                    actions.keepEditing()
                    state.value = state.value.copy(sheet = state.value.sheet?.copy(discardAsk = null))
                }

                override fun discardChanges() {
                    actions.discardChanges()
                    state.value = state.value.copy(sheet = null)
                }
            }
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { HomeScreen(state.value, host, NoPhotos) }
        }
        rule.waitForIdle()
        return state
    }

    @Test
    fun givenASheet_whenShown_thenTheJournalIsFoldedToOneButton_andATapOpensTheNoteAndPhotos() {
        show(HomeSheet(quest()))

        scrollSheetTo(Strings.noteOrPhotosOptional.string())
        rule.onAllNodesWithText(Strings.whatToRemember.string()).assertCountEquals(0)
        rule.onAllNodesWithText(Strings.addPhotos.string()).assertCountEquals(0)

        rule.onNodeWithText(Strings.noteOrPhotosOptional.string()).performClick()
        rule.waitForIdle()

        rule.onNodeWithText(Strings.whatToRemember.string()).assertExists()
        rule.onNodeWithText(Strings.addPhotos.string()).assertExists()
    }

    @Test
    fun givenTheOpenNote_whenTyped_thenEachChangeIsReported() {
        show(HomeSheet(quest()))
        scrollSheetTo(Strings.noteOrPhotosOptional.string())
        rule.onNodeWithText(Strings.noteOrPhotosOptional.string()).performClick()
        rule.waitForIdle()

        rule.onNode(hasSetTextAction()).performTextInput("Γέλασε")
        rule.waitForIdle()

        assertEquals("Γέλασε", actions.notes.last())
        // While typing, the keyboard can be hidden.
        rule.onNodeWithContentDescription(Strings.hideKeyboard.string()).assertExists()
    }

    @Test
    fun givenTwoPhotos_whenShown_thenTheCoverIsMarkedAndPlusIsOffered() {
        show(HomeSheet(quest(), journal = JournalDraft(photos = drafts(2))))

        val cover = square(1, 2, isCover = true)
        scrollSheetTo(cover)
        rule.onNode(hasContentDescription(cover)).assertExists()
        rule.onNode(hasContentDescription(square(2, 2))).assertExists()
        rule.onNode(hasContentDescription(Strings.addPhotos.string())).assertExists()
        rule.onAllNodesWithText(Strings.photoLimit(PhotoDrafts.LIMIT).string()).assertCountEquals(0)
    }

    @Test
    fun givenFivePhotos_whenShown_thenTheLimitShowsAndNoPlus() {
        show(HomeSheet(quest(), journal = JournalDraft(photos = drafts(5))))

        scrollSheetTo(Strings.photoLimit(PhotoDrafts.LIMIT).string())
        rule.onNodeWithText(Strings.photoLimit(PhotoDrafts.LIMIT).string()).assertExists()
        rule.onAllNodes(hasContentDescription(Strings.addPhotos.string())).assertCountEquals(0)
    }

    @Test
    fun givenTwoPhotos_whenTalkBackActsOnThem_thenMakeCoverAndRemoveAreOffered_theCoverOnlyRemove() {
        show(HomeSheet(quest(), journal = JournalDraft(photos = drafts(2))))
        scrollSheetTo(square(2, 2))

        val second = rule.onNode(hasContentDescription(square(2, 2)))
        assertEquals(listOf(Strings.makeCover.string(), Strings.remove.string()), customActions(second))
        val cover = rule.onNode(hasContentDescription(square(1, 2, isCover = true)))
        assertEquals(listOf(Strings.remove.string()), customActions(cover))

        second.fetchSemanticsNode().config[SemanticsActions.CustomActions][0].action()
        second.fetchSemanticsNode().config[SemanticsActions.CustomActions][1].action()
        cover.fetchSemanticsNode().config[SemanticsActions.CustomActions][0].action()

        assertEquals(listOf("picked-1"), actions.covers)
        assertEquals(listOf("picked-1", "picked-0"), actions.removed)
    }

    @Test
    fun givenPhotosThatCouldntBeOpened_whenShown_thenTheNoteIsAPoliteLiveRegion() {
        show(HomeSheet(quest(), journal = JournalDraft(photos = drafts(1), unreadCount = 2)))

        val note = Strings.photosCouldntBeOpened(2).string()
        scrollSheetTo(note)
        rule
            .onNodeWithText(
                note,
            ).assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun givenACameraShotThatCouldntBeKept_whenShown_thenTheNoteIsAPoliteLiveRegion() {
        show(HomeSheet(quest(), journal = JournalDraft(note = "x", cameraFailed = true)))

        val note = Strings.thatPhotoCouldntBeKept.string()
        scrollSheetTo(note)
        rule
            .onNodeWithText(
                note,
            ).assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun givenALastJournalWithANote_whenShown_thenItReadsLastTimeYouWroteAsOneNodeWithShowPhotos() {
        val title = Strings.lastTimeYouWrote(LocalizedText.DayMonth(LocalDate.of(2026, 11, 3)))
        show(HomeSheet(quest().copy(lastJournal = LastJournal(title, "Γέλασε", listOf("a", "b")))))

        val node = rule.onNode(hasText(title.string()) and hasText("Γέλασε"))
        node.assertIsDisplayed()
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, Strings.photosCount(2).string()))
        assertEquals(listOf(Strings.showPhotos.string()), customActions(node))
    }

    @Test
    fun givenALastJournalOfPhotosAlone_whenShown_thenItReadsLastTimeWithNoNote() {
        val title = Strings.lastTime(LocalizedText.DayMonth(LocalDate.of(2026, 3, 5)))
        show(HomeSheet(boss().copy(lastJournal = LastJournal(title, null, listOf("a")))))

        rule.onNodeWithText(title.string()).assertIsDisplayed()
        rule.onNode(hasText(title.string())).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, Strings.photosCount(1).string()),
        )
    }

    @Test
    fun givenALastJournal_whenItsThumbnailIsTapped_thenTheViewerOpensAtTheFirstPhoto() {
        val title = Strings.lastTime(LocalizedText.DayMonth(LocalDate.of(2026, 3, 5)))
        show(HomeSheet(quest().copy(lastJournal = LastJournal(title, null, listOf("a", "b")))), photos = jpegs)

        rule.onNode(hasText(title.string())).performTouchInput { click(Offset(44.dp.toPx(), 44.dp.toPx())) }
        rule.waitForIdle()

        rule.onNodeWithText("1 / 2").assertIsDisplayed()
        rule.onNode(hasContentDescription(page(1, 2))).assertIsDisplayed()
    }

    @Test
    fun givenTheViewer_whenThePageTurns_thenTheCounterFollows_andCloseCloses() {
        openViewer(listOf("a", "b"), jpegs)

        rule
            .onNode(
                hasScrollAction() and hasAnyDescendant(hasContentDescription(page(1, 2))),
            ).performSemanticsAction(SemanticsActions.PageRight)
        rule.waitForIdle()
        rule.onNodeWithText("2 / 2").assertIsDisplayed()
        rule.onNode(hasContentDescription(page(2, 2))).assertIsDisplayed()

        rule.onAllNodesWithContentDescription(Strings.close.string()).onLast().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("2 / 2").assertCountEquals(0)
    }

    @Test
    fun givenTheViewer_whenBackIsPressed_thenItClosesAndTheSheetStays() {
        openViewer(listOf("a", "b"), jpegs)

        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()

        rule.onAllNodesWithText("1 / 2").assertCountEquals(0)
        rule.onNode(hasText(QUEST_TITLE) and isHeading()).assertExists()
        assertEquals(0, actions.dismissals)
    }

    @Test
    fun givenAPhotoThatCantBeRead_whenViewed_thenItSaysSo() {
        openViewer(listOf("gone"), NoPhotos)

        rule.waitUntil(TIMEOUT) {
            rule
                .onAllNodes(hasStateDescription(Strings.thisPhotoCantBeShown.string()))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        rule
            .onNode(
                hasContentDescription(page(1, 1)),
            ).assert(hasStateDescription(Strings.thisPhotoCantBeShown.string()))
    }

    @Test
    fun givenTheQuestion_whenShown_thenDiscardAndKeepEditingAreRecorded_andBackKeepsEditing() {
        show(HomeSheet(quest(), journal = JournalDraft(note = "x"), discardAsk = DiscardAsk.CLOSE))

        rule.onNodeWithText(Strings.discardChangesQuestion.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.discard.string()).performClick()
        rule.onNodeWithText(Strings.keepEditing.string()).performClick()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()

        assertEquals(1, actions.discards)
        assertEquals(2, actions.keptEditing)
    }

    @Test
    fun givenAnUnsavedNote_whenBackIsPressed_thenTheQuestionShowsAndTheSheetStays() {
        val state = showStateful(HomeSheet(quest(), journal = JournalDraft(note = "x")))

        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()

        rule.onNodeWithText(Strings.discardChangesQuestion.string()).assertIsDisplayed()
        rule.onNode(hasText(QUEST_TITLE) and isHeading()).assertExists()
        assertTrue(state.value.sheet != null)

        // Back again, on the question, is Keep editing: the sheet is still up.
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()
        rule.onAllNodesWithText(Strings.discardChangesQuestion.string()).assertCountEquals(0)
        rule.onNode(hasText(QUEST_TITLE) and isHeading()).assertIsDisplayed()
    }

    @Test
    fun givenAnUnsavedNote_whenTheScrimIsTapped_thenTheQuestionShowsAndTheSheetStays() {
        showStateful(HomeSheet(quest(), journal = JournalDraft(note = "x")))

        val closeSheet = instrumentation.targetContext.getString(androidx.compose.ui.R.string.close_sheet)
        rule.onNode(hasContentDescription(closeSheet)).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()

        rule.onNodeWithText(Strings.discardChangesQuestion.string()).assertIsDisplayed()
        rule.onNode(hasText(QUEST_TITLE) and isHeading()).assertExists()
    }

    @Test
    fun givenAnUnsavedNote_whenCloseIsTapped_thenTheQuestionShows_andDiscardCloses() {
        showStateful(HomeSheet(quest(), journal = JournalDraft(note = "x")))

        rule.onNodeWithContentDescription(Strings.close.string()).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(Strings.discardChangesQuestion.string()).assertIsDisplayed()

        rule.onNodeWithText(Strings.discard.string()).performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText(QUEST_TITLE).assertCountEquals(0)
    }

    @Test
    fun givenNothingToLose_whenBackIsPressed_thenTheSheetClosesWithoutAsking() {
        showStateful(HomeSheet(quest()))

        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()

        rule.onAllNodesWithText(Strings.discardChangesQuestion.string()).assertCountEquals(0)
        rule.onAllNodesWithText(QUEST_TITLE).assertCountEquals(0)
    }

    @Test
    fun givenASaveUnderWay_whenBackIsPressed_thenNothingAsks_andTheJournalWaits() {
        showStateful(HomeSheet(quest(), journal = JournalDraft(note = "x")), isSaving = true)

        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()

        assertEquals(0, actions.dismissals)
        rule.onAllNodesWithText(Strings.discardChangesQuestion.string()).assertCountEquals(0)
        scrollSheetTo(Strings.addPhotos.string())
        rule
            .onNode(hasText(Strings.addPhotos.string()) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Role))
            .assertIsNotEnabled()
    }

    @Test
    fun givenPhotosLoading_whenShown_thenTheButtonWaits() {
        show(HomeSheet(quest(), journal = JournalDraft(photos = PhotoDrafts().startLoading(2))))

        scrollSheetTo(Strings.iDidIt.string())
        rule
            .onNode(hasText(Strings.iDidIt.string()) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Role))
            .assertIsNotEnabled()
    }

    @Test
    fun givenTheLargestText_whenScrolled_thenTheJournalAndTheButtonAreReached() {
        show(HomeSheet(boss()), fontScale = 2f)

        scrollSheetTo(Strings.noteOrPhotosOptional.string())
        rule.onNodeWithText(Strings.noteOrPhotosOptional.string()).assertIsDisplayed()
        scrollSheetTo(Strings.weMadeItThrough.string())
        rule.onNodeWithText(Strings.weMadeItThrough.string()).assertIsDisplayed()
    }

    @Test
    fun givenAJournalWithPhotosAndALastJournal_whenShown_thenNoTextSaysXp() {
        val title = Strings.lastTime(LocalizedText.DayMonth(LocalDate.of(2026, 3, 5)))
        show(
            HomeSheet(
                quest().copy(lastJournal = LastJournal(title, "x", listOf("a"))),
                journal = JournalDraft(photos = drafts(2)),
            ),
        )

        rule.onAllNodesWithText("XP", substring = true, ignoreCase = true).assertCountEquals(0)
        rule.onAllNodes(hasContentDescription("XP", substring = true, ignoreCase = true)).assertCountEquals(0)
    }

    /** A last journal's viewer, opened through its "Show photos" action. */
    private fun openViewer(
        ids: List<String>,
        photos: PhotoLoader,
    ) {
        val title = Strings.lastTime(LocalizedText.DayMonth(LocalDate.of(2026, 3, 5)))
        show(HomeSheet(quest().copy(lastJournal = LastJournal(title, null, ids))), photos = photos)
        val node = rule.onNode(hasText(title.string()))
        node
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
            .single()
            .action()
        rule.waitForIdle()
        rule.onNode(hasContentDescription(page(1, ids.size))).assertIsDisplayed()
    }

    private fun customActions(node: SemanticsNodeInteraction): List<String> =
        node.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }

    private fun hasStateDescription(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    /** "Photo 1 of 2, Ο καναπές", and ", Cover" on the first. */
    private fun square(
        number: Int,
        count: Int,
        isCover: Boolean = false,
    ): String {
        val parts =
            listOf(Strings.photoOf(number, count), Verbatim(QUEST_TITLE)) +
                if (isCover) listOf(Strings.cover) else emptyList()
        return LocalizedText.Joined(parts, ", ").string()
    }

    private fun page(
        number: Int,
        count: Int,
    ): String = square(number, count)

    /** The sheet's own column, not home's list under it. */
    private fun scrollSheetTo(text: String) {
        rule
            .onNode(hasScrollAction() and hasAnyDescendant(hasText(QUEST_TITLE) or hasText(BOSS_TITLE)))
            .performScrollToNode(hasText(text) or hasContentDescription(text))
    }

    private companion object {
        const val QUEST_TITLE = "Ο καναπές"
        const val BOSS_TITLE = "Ο πρώτος πυρετός"
        const val TIMEOUT = 5_000L
        val CHILD: UUID = UUID.randomUUID()

        /** A tiny real JPEG, as a draft copy is. */
        val jpeg: ByteArray =
            ByteArrayOutputStream()
                .also { out ->
                    Bitmap
                        .createBitmap(16, 12, Bitmap.Config.ARGB_8888)
                        .apply {
                            eraseColor(Color.RED)
                        }.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }.toByteArray()

        /** Every stored photo reads as [jpeg]. */
        val jpegs: PhotoLoader = GetPhotoUseCase { _, _ -> jpeg }

        fun drafts(count: Int) =
            PhotoDrafts((0 until count).map { PhotoDraft.picked(PickedPhoto(jpeg), key = "picked-$it") })

        fun quest() =
            QuestDetail(
                id = "sofa",
                childID = CHILD,
                title = Verbatim(QUEST_TITLE),
                description = Verbatim("Μην αποκοιμηθείς με το μωρό"),
                reward = Strings.care,
                tip = null,
                footer = null,
            )

        fun boss() =
            BossDetail(
                id = "fever",
                childID = CHILD,
                title = Verbatim(BOSS_TITLE),
                intro = Verbatim("Ζεστό μέτωπο τα μεσάνυχτα"),
                guide = listOf(Verbatim("Μέτρησε τη θερμοκρασία")),
                reward = Verbatim("Ψύχραιμος"),
                recorded = null,
            )
    }
}

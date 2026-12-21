package app.dadsaga.presentation.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Joined
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.EntryDateWindow
import app.dadsaga.presentation.shared.pressBack
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

/**
 * Home's quest and boss sheets (ADR-0099 §8) with fixed states and a recorder of its actions. Run by hand on the
 * emulator: `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class HomeSheetDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources =
        InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val actions = RecordingHomeActions()

    private fun show(
        sheet: HomeSheet,
        fontScale: Float = 1f,
        isSaving: Boolean = false,
    ) {
        val state = HomeViewState.Loaded(HomeScreenDeviceTests.content(), sheet = sheet, isSaving = isSaving)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) { HomeScreen(state, actions, NoPhotos) }
            }
        }
        rule.waitForIdle()
    }

    /** A link to the quest already open closes its sheet and opens it again at once (ADR-0113 §5). */
    @Test
    fun givenASheetHiding_whenTheSameCardOpensAgain_thenItShowsAndStays() {
        val content = HomeScreenDeviceTests.content()
        val sheet = HomeSheet(quest())
        var state by mutableStateOf(HomeViewState.Loaded(content, sheet = sheet))
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { HomeScreen(state, actions, NoPhotos) }
        }
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        state = state.copy(sheet = null)
        rule.mainClock.advanceTimeBy(HALF_HIDDEN_MILLIS)
        state = state.copy(sheet = sheet)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        rule.onNodeWithText(QUEST_TITLE).assertIsDisplayed()
    }

    @Test
    fun givenAQuestWithAMedicalTip_whenShown_thenItsSkillHeadingsNumberedStepsAndFooterShow() {
        show(HomeSheet(quest()))

        // The card under the sheet names the skill too.
        rule.onNode(hasText(Strings.care.string()) and hasAnyAncestor(sheetColumn())).assertIsDisplayed()
        rule.onNode(hasText(QUEST_TITLE) and isHeading()).assertIsDisplayed()
        rule.onNode(hasText(TIP_TITLE) and isHeading()).assertIsDisplayed()
        // Each step one node, its number read before it.
        rule.onNode(hasText("1") and hasText(STEP_ONE)).assertExists()
        rule.onNode(hasText("2") and hasText(STEP_TWO)).assertExists()
        rule.onNodeWithText(Strings.medicalDisclaimer.string()).assertExists()
    }

    @Test
    fun givenAQuestWithNoTip_whenShown_thenNoFooter() {
        show(HomeSheet(quest().copy(tip = null, footer = null)))

        rule.onAllNodesWithText(Strings.medicalDisclaimer.string()).assertCountEquals(0)
        rule.onAllNodesWithText(TIP_TITLE).assertCountEquals(0)
    }

    @Test
    fun givenAQuest_whenIDidItAndCloseAreTapped_thenBothAreRecorded() {
        show(HomeSheet(quest()))

        scrollSheetTo(Strings.iDidIt.string())
        rule.onNodeWithText(Strings.iDidIt.string()).performClick()
        rule.onNodeWithContentDescription(Strings.close.string()).performClick()

        assertEquals(1, actions.completions)
        assertEquals(1, actions.dismissals)
    }

    @Test
    fun givenABoss_whenShown_thenItsBadgeTheGuideTheFooterAndTheButtonShow() {
        show(HomeSheet(boss()))

        rule.onNodeWithText(BADGE).assertIsDisplayed()
        rule.onNode(hasText(BOSS_TITLE) and isHeading()).assertIsDisplayed()
        rule.onNode(hasText(Strings.survivalGuide.string()) and isHeading()).assertExists()
        rule.onNodeWithText(Strings.medicalDisclaimer.string()).assertExists()
        scrollSheetTo(Strings.weMadeItThrough.string())
        rule.onNodeWithText(Strings.weMadeItThrough.string()).performClick()

        assertEquals(1, actions.defeats)
    }

    @Test
    fun givenASituationalBossRecorded_whenShown_thenItReadsYouWereThereWithNoButton() {
        val recorded = Joined(listOf(Strings.youWereThere, Verbatim(BADGE)))
        show(HomeSheet(boss().copy(recorded = recorded)))

        scrollSheetTo(recorded.string())
        rule.onNodeWithText(recorded.string()).assertIsDisplayed()
        rule.onAllNodesWithText(Strings.weMadeItThrough.string()).assertCountEquals(0)
    }

    @Test
    fun givenASaveUnderWay_whenShown_thenTheButtonAndCloseWait() {
        show(HomeSheet(quest()), isSaving = true)

        rule.onNodeWithContentDescription(Strings.close.string()).assertIsNotEnabled()
        scrollSheetTo(Strings.iDidIt.string())
        rule
            .onNode(hasText(Strings.iDidIt.string()) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Role))
            .assertIsNotEnabled()
    }

    @Test
    fun givenAFailedSave_whenShown_thenTheErrorIsAPoliteLiveRegionAndTheButtonWorks() {
        show(HomeSheet(quest(), error = Strings.saveFailed))

        val error = Strings.saveFailed.string()
        scrollSheetTo(error)
        rule
            .onNodeWithText(error)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        rule.onNodeWithContentDescription(Strings.close.string()).assertIsEnabled()
    }

    @Test
    fun givenTheLargestText_whenScrolled_thenTheButtonIsReached() {
        show(HomeSheet(boss()), fontScale = 2f)

        scrollSheetTo(Strings.weMadeItThrough.string())
        rule.onNodeWithText(Strings.weMadeItThrough.string()).assertIsDisplayed()
    }

    @Test
    fun givenASheet_whenShown_thenNoTextSaysXp() {
        show(HomeSheet(quest()))

        rule.onAllNodesWithText("XP", substring = true, ignoreCase = true).assertCountEquals(0)
        rule.onAllNodes(hasContentDescription("XP", substring = true, ignoreCase = true)).assertCountEquals(0)
    }

    @Test
    fun givenASheetShown_whenTheViewModelClosesIt_thenItHidesAndLeaves() {
        val state = mutableStateOf(HomeViewState.Loaded(HomeScreenDeviceTests.content(), sheet = HomeSheet(quest())))
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { HomeScreen(state.value, actions, NoPhotos) }
        }
        rule.waitForIdle()
        rule.onNode(hasText(QUEST_TITLE) and isHeading()).assertIsDisplayed()

        state.value = state.value.copy(sheet = null)
        rule.waitForIdle()

        rule.onAllNodesWithText(QUEST_TITLE).assertCountEquals(0)
    }

    @Test
    fun givenASaveUnderWay_whenBackIsPressed_thenTheSheetStays() {
        show(HomeSheet(quest()), isSaving = true)

        rule.pressBack()

        rule.onNode(hasText(QUEST_TITLE) and isHeading()).assertIsDisplayed()
        assertEquals(0, actions.dismissals)
    }

    @Test
    fun givenNoSave_whenBackIsPressed_thenTheCloseIsAskedFor() {
        show(HomeSheet(quest()))

        rule.pressBack()

        assertEquals(1, actions.dismissals)
    }

    /** The sheet's own column, not home's list under it. */
    private fun scrollSheetTo(text: String) {
        rule
            .onNode(hasScrollAction() and sheetColumn())
            .performScrollToNode(hasText(text))
    }

    private fun sheetColumn(): SemanticsMatcher = hasAnyDescendant(hasText(QUEST_TITLE) or hasText(BOSS_TITLE))

    private companion object {
        const val HALF_HIDDEN_MILLIS = 100L
        const val QUEST_TITLE = "Ο καναπές"
        const val TIP_TITLE = "Ο καναπές είναι παγίδα"
        const val STEP_ONE = "Ξάπλωσε στο κρεβάτι"
        const val STEP_TWO = "Βάλε ξυπνητήρι"
        const val BOSS_TITLE = "Ο πρώτος πυρετός"
        const val BADGE = "Ψύχραιμος"
        val CHILD: UUID = UUID.randomUUID()

        val WINDOW = EntryDateWindow(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 1))

        fun quest() =
            QuestDetail(
                id = "sofa",
                childID = CHILD,
                title = Verbatim(QUEST_TITLE),
                description = Verbatim("Μην αποκοιμηθείς με το μωρό"),
                reward = Strings.care,
                tip = TipDetail(Verbatim(TIP_TITLE), listOf(Verbatim(STEP_ONE), Verbatim(STEP_TWO))),
                footer = Strings.medicalDisclaimer,
                dateWindow = WINDOW,
            )

        fun boss() =
            BossDetail(
                id = "fever",
                childID = CHILD,
                title = Verbatim(BOSS_TITLE),
                intro = Verbatim("Ζεστό μέτωπο τα μεσάνυχτα"),
                guide = listOf(Verbatim("Μέτρησε τη θερμοκρασία"), Verbatim("Πάρε τον γιατρό")),
                reward = Verbatim(BADGE),
                recorded = null,
                dateWindow = WINDOW,
            )
    }
}

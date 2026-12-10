package app.dadsaga.presentation.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.designsystem.LocalHapticsEnabled
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.home.HomeScreenDeviceTests.Companion.WORLD
import app.dadsaga.presentation.home.HomeScreenDeviceTests.Companion.content
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Home's celebrations, Undo bar, title card and news on the screen (ADR-0100 §11), with fixed states, a recorder of the
 * actions and one of the haptics. Run by hand on the emulator: `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class HomeCelebrationDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources =
        InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val actions = RecordingHomeActions()
    private val haptics = RecordingHaptics()

    private fun show(
        state: () -> HomeViewState,
        fontScale: Float = 1f,
        hapticsEnabled: Boolean = true,
    ) {
        rule.setContent { Home(state(), fontScale, hapticsEnabled) }
    }

    @Composable
    private fun Home(
        state: HomeViewState,
        fontScale: Float = 1f,
        hapticsEnabled: Boolean = true,
    ) {
        DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                CompositionLocalProvider(
                    LocalHapticFeedback provides haptics,
                    LocalHapticsEnabled provides hapticsEnabled,
                ) { HomeScreen(state, actions, NoPhotos) }
            }
        }
    }

    private fun loaded(
        celebration: Celebration? = null,
        undo: UndoOffer? = null,
        titleCard: TitleCard? = null,
        reminderOffer: ReminderOffer? = null,
        news: SpokenNews? = null,
    ) = HomeViewState.Loaded(
        content(),
        titleCard = titleCard,
        reminderOffer = reminderOffer,
        celebration = celebration,
        undo = undo,
        news = news,
    )

    // The celebration

    @Test
    fun givenAQuestRecorded_whenCelebrated_thenTheSkillShowsWithNoXpOrNextTitleAndTheCheersKeyTapPlaysOnce() {
        show({ loaded(celebration = QUEST_CELEBRATION) })

        rule.onNodeWithText(Strings.yourPatienceGrew.string(), useUnmergedTree = true).assertIsDisplayed()
        rule.onNode(hasContentDescription(Strings.yourPatienceGrew.string())).assertIsDisplayed()
        rule.onAllNodesWithText("XP", substring = true, ignoreCase = true).assertCountEquals(0)
        rule.onAllNodesWithText("Level up", substring = true, ignoreCase = true).assertCountEquals(0)
        rule.onAllNodesWithText(NEXT_TITLE, substring = true).assertCountEquals(0)
        // The dad's cheer's key tap, home's own, so it plays with the hero scrolled away too; no Confirm.
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.VirtualKey), haptics.played)
    }

    @Test
    fun givenABossRecorded_whenCelebrated_thenItsBadgeShowsAndConfirmPlaysOnce() {
        show({ loaded(celebration = BOSS_CELEBRATION) })

        rule.onNodeWithText(BADGE, useUnmergedTree = true).assertIsDisplayed()
        rule.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.Confirm), haptics.played)
    }

    @Test
    fun givenACelebrationEnded_whenANewViewModelCountsFromTheSameIdAgain_thenItPlaysAgain() {
        var celebration by mutableStateOf<Celebration?>(BOSS_CELEBRATION)
        show({ loaded(celebration = celebration) })
        rule.waitForIdle()

        celebration = null
        rule.waitForIdle()
        celebration = BOSS_CELEBRATION
        rule.waitForIdle()

        assertEquals(listOf(HapticFeedbackType.Confirm, HapticFeedbackType.Confirm), haptics.played)
    }

    @Test
    fun givenHapticsOff_whenABossIsCelebrated_thenNoConfirmPlays() {
        show({ loaded(celebration = BOSS_CELEBRATION) }, hapticsEnabled = false)

        rule.waitForIdle()
        assertTrue(haptics.played.isEmpty())
    }

    @Test
    fun givenABossCelebrated_whenTheActivityIsRecreated_thenNothingPlaysAgain() {
        val restoration = StateRestorationTester(rule)
        restoration.setContent { Home(loaded(celebration = BOSS_CELEBRATION)) }
        rule.waitForIdle()
        assertEquals(1, haptics.played.count { it == HapticFeedbackType.Confirm })

        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        assertEquals(1, haptics.played.count { it == HapticFeedbackType.Confirm })
    }

    // The Undo bar

    @Test
    fun givenAnOffer_whenUndoIsTapped_thenSavedShowsAndTheUndoIsRecorded() {
        show({ loaded(undo = UndoOffer(1)) })

        rule.onNodeWithText(Strings.saved.string(), useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText(Strings.undo.string(), useUnmergedTree = true).performClick()

        assertEquals(1, actions.undos)
    }

    @Test
    fun givenAFailedUndo_whenShown_thenCouldntUndoIsAPoliteLiveRegion() {
        show({ loaded(undo = UndoOffer(1, didFail = true)) })

        rule
            .onNode(hasText(Strings.undoFailed.string()))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun givenTheLargestText_whenTheBarShows_thenItStacksAndTheListEndsAboveIt() {
        show({ loaded(undo = UndoOffer(1)) }, fontScale = LARGEST)

        val message = rule.onNodeWithText(Strings.saved.string(), useUnmergedTree = true).getBoundsInRoot()
        val undo = rule.onNodeWithText(Strings.undo.string(), useUnmergedTree = true).getBoundsInRoot()
        assertTrue("Undo ${undo.top} is under the message ${message.bottom}", undo.top >= message.bottom)
        val list = rule.onNode(hasScrollAction()).getBoundsInRoot()
        assertTrue("the list ends at ${list.bottom}, the bar starts at ${message.top}", list.bottom <= message.top)
    }

    // The title card

    @Test
    fun givenANewTitle_whenShown_thenItsCardIsBeforeTheWorldAndNiceClosesIt() {
        show({ loaded(titleCard = TITLE_CARD) })

        rule.onNodeWithText(TITLE_CARD.title.string(), useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText(TITLE_CARD.level.string(), useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText(TITLE_CARD.message!!.string(), useUnmergedTree = true).assertIsDisplayed()
        val card = rule.onNodeWithText(TITLE_CARD.title.string(), useUnmergedTree = true).getBoundsInRoot()
        val world = rule.onNodeWithText(WORLD).getBoundsInRoot()
        assertTrue("the card ${card.top} is above the world ${world.top}", card.top < world.top)

        rule.onNodeWithText(Strings.nice.string()).performClick()

        assertEquals(1, actions.titleCardsClosed)
    }

    // The reminder's offer

    @Test
    fun givenTheReminderOffer_whenShown_thenItsTextsAreOneNodeBeforeTheWorldAndEachAnswerAButton() {
        val message = Strings.reminderExplainer(LocalizedText.WeekdayTime(DayOfWeek.SATURDAY, LocalTime.of(10, 0)))
        show({ loaded(reminderOffer = ReminderOffer(message)) })

        val texts = rule.onNode(hasText(Strings.aReminderOnceAWeek.string()) and hasText(message.string()))
        texts.assertIsDisplayed()
        assertTrue(texts.getBoundsInRoot().top < rule.onNodeWithText(WORLD).getBoundsInRoot().top)

        rule.onNodeWithText(Strings.noThanks.string()).assert(hasClickAction()).performClick()
        rule.onNodeWithText(Strings.yesSendIt.string()).assert(hasClickAction()).performClick()

        assertEquals(listOf(false, true), actions.reminderAnswers)
    }

    // The news

    @Test
    fun givenNews_whenItArrives_thenAfter600msItIsAPoliteLiveRegionAndHeardAndEmptyAfter3s() {
        rule.mainClock.autoAdvance = false
        show({ loaded(news = NEWS) })
        rule.mainClock.advanceTimeByFrame()
        rule.onAllNodes(hasContentDescription(NEWS_TEXT)).assertCountEquals(0)

        rule.mainClock.advanceTimeBy(SPEAK_AFTER_MILLIS)
        rule
            .onNode(hasContentDescription(NEWS_TEXT))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        assertEquals(listOf(NEWS), actions.spoken)

        rule.mainClock.advanceTimeBy(KEEP_FOR_MILLIS)
        rule.onAllNodes(hasContentDescription(NEWS_TEXT)).assertCountEquals(0)
    }

    @Test
    fun givenNoNews_whenTimePasses_thenNothingIsSaidUntilNewsArrives() {
        var state by mutableStateOf(loaded())
        rule.mainClock.autoAdvance = false
        show({ state })
        rule.mainClock.advanceTimeBy(SPEAK_AFTER_MILLIS + KEEP_FOR_MILLIS)

        assertTrue(actions.spoken.isEmpty())
        state = loaded(news = NEWS)
        rule.mainClock.advanceTimeBy(SPEAK_AFTER_MILLIS)
        rule.onNode(hasContentDescription(NEWS_TEXT)).assertIsDisplayed()
    }

    private class RecordingHaptics : HapticFeedback {
        val played = mutableListOf<HapticFeedbackType>()

        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            played += hapticFeedbackType
        }
    }

    private companion object {
        const val BADGE = "Ατρόμητος"
        const val NEXT_TITLE = "Ήρεμη δύναμη"
        const val NEWS_TEXT = "Η φροντίδα σου μεγάλωσε. Έγινες «Νέος στο ταξίδι»."
        const val LARGEST = 2f
        const val SPEAK_AFTER_MILLIS = 650L
        const val KEEP_FOR_MILLIS = 3_000L
        val QUEST_CELEBRATION = Celebration(1, Strings.yourPatienceGrew, null)
        val BOSS_CELEBRATION = Celebration(2, Strings.yourCareGrew, Verbatim(BADGE))
        val TITLE_CARD =
            TitleCard(
                "new-to-the-journey",
                Strings.youBecame(Verbatim("Νέος στο ταξίδι")),
                Strings.level(1),
                Strings.youGot(Verbatim("Κούπα")),
            )
        val NEWS = SpokenNews(Verbatim(NEWS_TEXT), celebrationID = 1, titleID = "new-to-the-journey")
    }
}

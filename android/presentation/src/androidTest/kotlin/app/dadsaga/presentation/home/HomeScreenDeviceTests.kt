package app.dadsaga.presentation.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.ChildTrait
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Joined
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.ChildTab
import app.dadsaga.presentation.shared.CompanionStage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

/**
 * Home's screen (ADR-0098 §10) with fixed states and a recorder of its actions. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class HomeScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources =
        InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val actions = RecordingHomeActions()

    private fun show(
        state: HomeViewState,
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) { HomeScreen(state, actions, NoPhotos) }
            }
        }
    }

    private fun scrollTo(matcher: SemanticsMatcher) {
        rule.onNode(hasScrollAction()).performScrollToNode(matcher)
    }

    @Test
    fun givenHome_whenShown_thenTheHerosTitleIsAHeadingAndNamesTheDad() {
        show(HomeViewState.Loaded(content()))

        rule.onNode(hasText(HERO) and isHeading()).assertIsDisplayed()
        rule.onNodeWithContentDescription(HERO).assertIsDisplayed()
    }

    @Test
    fun givenSeveralChildren_whenAChildIsTapped_thenEachIsOneButtonSelectedAmongThemAndTheTapIsRecorded() {
        show(HomeViewState.Loaded(content(children = 2)))

        val nikos = rule.onNodeWithContentDescription(NIKOS)
        nikos.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).assertIsSelected()
        // TalkBack's double tap: the semantics' click, which the figure's own node sets.
        rule.onNodeWithContentDescription(MARIA).assertIsNotSelected().performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf(MARIA_ID), actions.chosen)
    }

    @Test
    fun givenOneChild_whenShown_thenNoPickerAndTheChildIsAButtonWithNoSelection() {
        show(HomeViewState.Loaded(content(children = 1)))

        rule
            .onNodeWithContentDescription(NIKOS)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        // The companion line alone: a segment would name him a second time.
        rule.onAllNodesWithText(NIKOS).assertCountEquals(1)
    }

    @Test
    fun givenSeveralChildren_whenAnotherSegmentIsChosen_thenThePickerRecordsIt() {
        show(HomeViewState.Loaded(content(children = 2)))

        rule.onNodeWithText(NIKOS).assertIsSelected()
        rule.onNodeWithText(MARIA).performClick()

        assertEquals(listOf(MARIA_ID), actions.chosen)
    }

    @Test
    fun givenTheStanding_whenShown_thenTheTitleIsReadAsSpokenAndTheSkillsAsOneNodeWithNoDigit() {
        show(HomeViewState.Loaded(content()))

        rule.onNodeWithContentDescription(TITLE_SPOKEN).assertIsDisplayed()
        val skills = Strings.yourSkills.string()
        val node = rule.onNode(hasContentDescription(skills, substring = true)).fetchSemanticsNode()
        val said = node.config[SemanticsProperties.ContentDescription].single()
        assertEquals(false, said.any(Char::isDigit))
        assertEquals(0, node.children.size)
    }

    @Test
    fun givenTheWorld_whenShown_thenItIsAHeadingWithItsTaglineAndTheArrivalLine() {
        show(HomeViewState.Loaded(content()))

        scrollTo(hasText(WORLD))
        rule.onNode(hasText(WORLD) and isHeading()).assertIsDisplayed()
        rule.onNodeWithText(TAGLINE).assertIsDisplayed()
        rule.onNodeWithText(Strings.unbornHint.string()).assertIsDisplayed()
    }

    @Test
    fun givenAnotherWorldShown_whenTheWayBackIsTapped_thenItsIdealLineShowsAndTheTapIsRecorded() {
        val ideal = Strings.ideallyFromMonths(9)
        show(HomeViewState.Loaded(content().copy(idealLine = ideal, showsAnotherWorld = true)))

        scrollTo(hasText(Strings.backToTheCurrentWorld.string()))
        rule.onNodeWithText(ideal.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.backToTheCurrentWorld.string()).assert(hasClickAction()).performClick()

        assertEquals(1, actions.currentWorldShown)
    }

    @Test
    fun givenTheCurrentWorld_whenShown_thenThereIsNoWayBack() {
        show(HomeViewState.Loaded(content()))

        scrollTo(hasText(WORLD))
        rule.onNodeWithText(Strings.backToTheCurrentWorld.string()).assertDoesNotExist()
    }

    @Test
    fun givenAChildBeyondTheContent_whenShown_thenTheEmptyMessageShowsWithTheArrivalLine() {
        val empty =
            content().copy(
                worldTitle = null,
                worldTagline = null,
                emptyMessage = Strings.adventuresComingSoon,
                cards = emptyList(),
            )
        show(HomeViewState.Loaded(empty))

        val message = Strings.adventuresComingSoon.string()
        scrollTo(hasText(message))
        rule.onNode(hasText(message) and isHeading()).assertIsDisplayed()
        rule.onNodeWithText(Strings.unbornHint.string()).assertIsDisplayed()
    }

    @Test
    fun givenQuestsAndABoss_whenShown_thenTheCardsAreInOrderWithBossAndTheFootnotes() {
        show(HomeViewState.Loaded(content()))

        scrollTo(hasText(QUEST))
        rule.onNodeWithText(Strings.doneTimes(2).string()).assertIsDisplayed()
        scrollTo(hasText(BOSS_TITLE))
        rule.onNodeWithText(Strings.boss.string()).assertIsDisplayed()
        rule.onNodeWithText(DEFEATED).assertIsDisplayed()
        val quest =
            rule
                .onNodeWithText(QUEST)
                .fetchSemanticsNode()
                .boundsInRoot.top
        val boss =
            rule
                .onNodeWithText(BOSS_TITLE)
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertEquals(true, quest < boss)
    }

    @Test
    fun givenAFirst_whenShown_thenTheHeadingTheCountAndTheCardsDayShow() {
        show(HomeViewState.Loaded(content()))

        val heading = Strings.legendaryMoments.string()
        scrollTo(hasText(MOMENT_TITLE))
        rule.onNode(hasText(heading) and isHeading()).assertIsDisplayed()
        rule.onNodeWithText("1").assertIsDisplayed()
        val day = LocalizedText.Day(MOMENT_DAY).string()
        rule.onNodeWithText(day, substring = true).assertIsDisplayed()
    }

    @Test
    fun givenNoFirst_whenShown_thenTheEmptyTextShows() {
        show(HomeViewState.Loaded(content().copy(moments = Moments(0, emptyList(), Strings.firstsEmpty))))

        val empty = Strings.firstsEmpty.string()
        scrollTo(hasText(empty))
        rule.onNodeWithText(empty).assertIsDisplayed()
    }

    @Test
    fun givenHome_whenShown_thenNoTextSaysXp() {
        show(HomeViewState.Loaded(content(children = 2)))

        rule.onAllNodesWithText("XP", substring = true, ignoreCase = true).assertNone()
        rule.onAllNodes(hasContentDescription("XP", substring = true, ignoreCase = true)).assertNone()
    }

    @Test
    fun givenAFailedLoad_whenTryAgainIsTapped_thenTheRetryIsRecorded() {
        show(HomeViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain))

        rule.onNodeWithText(Strings.contentFailedToLoad.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.tryAgain.string()).performClick()

        assertEquals(1, actions.retries)
    }

    @Test
    fun givenTheLargestText_whenScrolled_thenTheMomentsAreReached() {
        show(HomeViewState.Loaded(content(children = 2)), fontScale = 2f)

        scrollTo(hasText(MOMENT_TITLE))
        rule.onNodeWithText(MOMENT_TITLE).assertIsDisplayed()
    }

    @Test
    fun givenACardOpened_whenTapped_thenItIsAButtonAndItsSheetIsAskedFor() {
        show(HomeViewState.Loaded(content(), openedDoneCards = setOf("lullaby", "colic")))

        scrollTo(hasText(BOSS_TITLE))
        rule
            .onNode(hasText(BOSS_TITLE, substring = true) and hasClickAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        scrollTo(hasText(QUEST))
        rule.onNode(hasText(QUEST, substring = true) and hasClickAction()).performClick()

        assertEquals(listOf("colic", "lullaby"), actions.cards)
    }

    @Test
    fun givenDoneCards_whenShown_thenEachIsOneFoldedButtonWithItsTitleBadgeAndDoneLineAndAnExpandAction() {
        show(HomeViewState.Loaded(content()))

        scrollTo(hasText(BOSS_TITLE))
        // The description, the skill and the tip wait in the whole card (ADR-0102 §2).
        rule.onAllNodesWithText(QUEST_SUBTITLE).assertNone()
        rule.onAllNodesWithText(BOSS_SUBTITLE).assertNone()
        rule.onAllNodesWithText(QUEST_HINT).assertNone()
        val boss = rule.onNode(hasText(BOSS_TITLE) and hasClickAction())
        boss.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.Text,
                listOf(BOSS_TITLE, Strings.boss.string(), DEFEATED).map(::AnnotatedString),
            ),
        )
        boss.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        val expand = boss.fetchSemanticsNode().config[SemanticsActions.Expand]
        assertEquals(Strings.showWholeCard.string(), expand.label)
        boss.performClick()
        rule
            .onNode(hasText(QUEST) and hasClickAction())
            .assert(hasText(Strings.doneTimes(2).string()))
            .performSemanticsAction(SemanticsActions.Expand)

        assertEquals(listOf("colic", "lullaby"), actions.opened)
        assertEquals(emptyList<String>(), actions.cards)
    }

    @Test
    fun givenADoneCardOpened_whenShown_thenItIsWholeWithNoExpandAction() {
        show(HomeViewState.Loaded(content(), openedDoneCards = setOf("lullaby")))

        scrollTo(hasText(QUEST_SUBTITLE))
        rule.onNodeWithText(QUEST_SUBTITLE).assertIsDisplayed()
        rule.onNodeWithText(QUEST_HINT).assertIsDisplayed()
        rule
            .onNode(hasText(QUEST) and hasClickAction())
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Expand))
        rule.onAllNodesWithText(BOSS_SUBTITLE).assertNone()
    }

    @Test
    fun givenTheLargestText_whenADoneCardIsShown_thenItsTitleAndDoneLineShowWhole() {
        show(HomeViewState.Loaded(content()), fontScale = 2f)

        scrollTo(hasText(DEFEATED))
        rule.onNodeWithText(BOSS_TITLE, substring = true).assertIsDisplayed()
        rule.onNodeWithText(DEFEATED, substring = true).assertIsDisplayed()
    }

    @Test
    fun givenWhenLifeChangesClosed_whenShown_thenItOffersToExpandWithNoCardAndATapOpensIt() {
        show(HomeViewState.Loaded(content()))

        val title = Strings.whenLifeChanges.string()
        scrollTo(hasText(title))
        val row = rule.onNode(hasText(title) and hasClickAction())
        row.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
        row.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Collapse))
        rule.onAllNodesWithText(SITUATIONAL).assertNone()
        row.performClick()
        row.performSemanticsAction(SemanticsActions.Expand)

        assertEquals(listOf(true, true), actions.situational)
    }

    @Test
    fun givenWhenLifeChangesOpen_whenShown_thenItOffersToCollapseAndShowsItsCards() {
        show(HomeViewState.Loaded(content(), situationalOpen = true))

        val title = Strings.whenLifeChanges.string()
        scrollTo(hasText(SITUATIONAL))
        rule.onNodeWithText(SITUATIONAL).assertIsDisplayed()
        val row = rule.onNode(hasText(title) and hasClickAction())
        row.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))
        row.performSemanticsAction(SemanticsActions.Collapse)

        assertEquals(listOf(false), actions.situational)
    }

    @Test
    fun givenNoBossForWhenLifeChanges_whenShown_thenThereIsNoRow() {
        show(HomeViewState.Loaded(content().copy(situational = emptyList())))

        rule.onAllNodesWithText(Strings.whenLifeChanges.string()).assertNone()
    }

    private fun SemanticsNodeInteractionCollection.assertNone() = assertCountEquals(0)

    internal companion object {
        const val HERO = "Ήρωας"
        const val NIKOS = "Νίκος"
        const val MARIA = "Μαρία"
        const val WORLD = "Ο κόσμος του νεογέννητου"
        const val TAGLINE = "Οι πρώτες εβδομάδες"
        const val QUEST = "Νανούρισμα"
        const val QUEST_SUBTITLE = "Τραγούδησέ του"
        const val QUEST_HINT = "Πώς να το κάνεις"
        const val BOSS_TITLE = "Οι κολικοί"
        const val BOSS_SUBTITLE = "Το κλάμα του απογεύματος"
        const val DEFEATED = "Νικήθηκε · Ατρόμητος"
        const val TITLE_SPOKEN = "Επίπεδο 2, Σίγουρα χέρια"
        const val MOMENT_TITLE = "😊 Πρώτο χαμόγελο"
        const val SITUATIONAL = "Μετακόμιση"
        val NIKOS_ID: UUID = UUID.randomUUID()
        val MARIA_ID: UUID = UUID.randomUUID()
        val MOMENT_DAY: LocalDate = LocalDate.of(2026, 3, 5)

        fun companion(
            id: UUID,
            name: String,
        ) = Companion(
            id,
            Verbatim(name),
            CompanionStage.BABY,
            ChildGender.BOY,
            AvatarSkin.MEDIUM_LIGHT,
            ChildFeatures.STANDARD,
            setOf(ChildTrait.SMILE),
        )

        fun content(children: Int = 1): HomeContent {
            val family = listOf(companion(NIKOS_ID, NIKOS), companion(MARIA_ID, MARIA)).take(children)
            val several = children > 1
            return HomeContent(
                heroTitle = Verbatim(HERO),
                hero = HomeHero(HeroStyle.entries.first(), AvatarSkin.MEDIUM_LIGHT, HeroFeatures(), emptyList(), 1),
                heroTagline = Verbatim("Κάθε μέρα λίγο καλύτερος"),
                companionLine = Joined(family.map { it.spokenName }),
                companions = family,
                selectedChildID = NIKOS_ID,
                childTabs = if (several) family.map { ChildTab(it.id, it.spokenName) } else emptyList(),
                selectedChildLine = if (several) Joined(listOf(Verbatim(NIKOS), Strings.monthsOld(4))) else null,
                title = TitleLine(Verbatim("Επίπεδο 2 · Σίγουρα χέρια"), Verbatim(TITLE_SPOKEN)),
                skills =
                    SkillMarks(
                        Joined(listOf(Strings.yourSkills, LocalizedText.AndList(SKILLS.map { it.second })), ", "),
                        SKILLS.mapIndexed { index, (symbol, name) -> SkillMark(symbol, name, index * 0.2) },
                    ),
                worldTitle = Verbatim(WORLD),
                worldTagline = Verbatim(TAGLINE),
                arrivalLine = Strings.unbornHint,
                emptyMessage = null,
                cards =
                    listOf(
                        HomeCard(
                            "lullaby",
                            CardKind.QUEST,
                            Verbatim(QUEST),
                            Verbatim(QUEST_SUBTITLE),
                            CardSymbol.CARE,
                            Strings.doneTimes(2),
                            Verbatim(QUEST_HINT),
                            Strings.care,
                        ),
                        HomeCard(
                            "colic",
                            CardKind.BOSS,
                            Verbatim(BOSS_TITLE),
                            Verbatim(BOSS_SUBTITLE),
                            CardSymbol.BOSS,
                            Verbatim(DEFEATED),
                            null,
                            null,
                        ),
                    ),
                situational = situationalCards(),
                moments =
                    Moments(
                        1,
                        listOf(
                            MomentCard(
                                UUID.randomUUID(),
                                Verbatim(MOMENT_TITLE),
                                Joined(listOf(LocalizedText.Day(MOMENT_DAY), Verbatim("Στο μπάνιο"))),
                            ),
                        ),
                        Strings.firstsEmpty,
                    ),
            )
        }

        fun situationalCards() =
            listOf(
                HomeCard(
                    "move",
                    CardKind.BOSS,
                    Verbatim(SITUATIONAL),
                    Verbatim("Νέο σπίτι"),
                    CardSymbol.BOSS,
                    null,
                    null,
                    null,
                ),
            )

        val SKILLS =
            listOf(
                CardSymbol.CARE to Strings.care,
                CardSymbol.PLAY to Strings.play,
                CardSymbol.PATIENCE to Strings.patience,
                CardSymbol.RESILIENCE to Strings.resilience,
            )
    }
}

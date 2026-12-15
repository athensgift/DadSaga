package app.dadsaga.presentation.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.LoadContentCatalogUseCase
import app.dadsaga.application.OpenedSagaCopy
import app.dadsaga.application.PickedFile
import app.dadsaga.application.RestoreSagaUseCase
import app.dadsaga.application.SaveProfileUseCase
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.datatransfer.DataImportViewModel
import app.dadsaga.presentation.shared.ChildCardState
import app.dadsaga.presentation.shared.CompanionStage
import app.dadsaga.presentation.shared.HeroOption
import app.dadsaga.presentation.shared.title
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID
import app.dadsaga.domain.LocalizedText as ContentText

/**
 * Onboarding's screens (ADR-0097 §13): with the real view model and doubles of its two use cases, through
 * `OnboardingRoute`, or with fixed states and a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val saves = mutableListOf<PlayerProfile>()

    /** An import never reached: the sheet is only drawn. */
    private val noRestore =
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

    /** Onboarding with its view model, today 2 December 2026 in UTC. */
    private fun showRoute(
        fontScale: Float = 1f,
        makeImport: ((CoroutineScope) -> DataImportViewModel)? = null,
    ): OnboardingViewModel {
        val viewModel =
            OnboardingViewModel(
                loadCatalog = LoadContentCatalogUseCase { CATALOG },
                saveProfile = SaveProfileUseCase { profile, _ -> saves += profile },
                onFinished = {},
                now = { NOW },
                zone = { ZoneOffset.UTC },
                makeImport = makeImport,
            )
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) { OnboardingRoute(viewModel) }
            }
        }
        rule.waitForIdle()
        return viewModel
    }

    private fun showScreen(
        state: OnboardingViewState,
        actions: OnboardingActions = Recorder(),
    ) {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { OnboardingScreen(state, actions) }
        }
    }

    private fun text(text: LocalizedText) = rule.onNodeWithText(text.string())

    /** A hero's title as the screen shows it, in the resources' language (ADR-0097 §6). */
    private fun ContentText.shown(): String = LocalizedText.Bilingual(el, en).string()

    private fun nameFields() = rule.onAllNodes(hasSetTextAction())

    private fun continueButton() = text(Strings.continueAction)

    private fun typeName(
        index: Int,
        name: String,
    ) {
        nameFields()[index].performScrollTo().performTextInput(name)
        rule.waitForIdle()
    }

    private fun toHeroStep() {
        typeName(0, "Νίκος")
        // Done closes the keyboard first, so the layout doesn't move under the tap that follows.
        nameFields()[0].performImeAction()
        rule.waitForIdle()
        continueButton().performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun heroCard(title: String) = rule.onNode(hasText(title, substring = true).and(hasClickAction()))

    private val isRadioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    @Test
    fun givenOnboarding_whenShown_thenTheWelcomeIsAHeadingAndThenTheHeroTitle() {
        showRoute()

        text(Strings.welcomeHero).assert(isHeading())
        toHeroStep()
        text(Strings.chooseYourHero).assert(isHeading())
    }

    @Test
    fun givenNoImport_whenShown_thenThereIsNoImportData() {
        showRoute()
        text(Strings.importData).assertDoesNotExist()
    }

    @Test
    fun givenAnImport_whenImportDataIsTapped_thenItsSheetOffersToChooseACopy() {
        val viewModel =
            showRoute(makeImport = { scope ->
                DataImportViewModel(noRestore, replacesSaga = false, onImported = {}, discardCopies = {}, scope = scope)
            })

        text(Strings.importData).performScrollTo().performClick()
        rule.waitForIdle()

        text(Strings.chooseACopy).assertIsDisplayed()
        text(Strings.importExplainer).assertIsDisplayed()
        assertNotNull(viewModel.importer.value)
    }

    @Test
    fun givenNoName_whenTypingOne_thenContinueIsEnabledButNotForABlankOne() {
        showRoute()
        continueButton().performScrollTo().assertIsNotEnabled()

        typeName(0, "   ")
        continueButton().assertIsNotEnabled()

        nameFields()[0].performTextReplacement("Νίκος")
        rule.waitForIdle()
        continueButton().assertIsEnabled()
    }

    @Test
    fun givenOneChild_whenAddingThree_thenAddIsGoneAndEachCanBeRemoved() {
        showRoute()
        rule.onAllNodesWithContentDescription(Strings.removeChild.string()).assertCountEquals(0)

        text(Strings.addAChild).performScrollTo().performClick()
        rule.onAllNodesWithContentDescription(Strings.removeChild.string()).assertCountEquals(2)
        repeat(2) { text(Strings.addAChild).performScrollTo().performClick() }

        rule.onAllNodesWithText(Strings.addAChild.string()).assertCountEquals(0)
        rule.onAllNodesWithContentDescription(Strings.removeChild.string()).assertCountEquals(4)
    }

    @Test
    fun givenThreeChildren_whenRemovingTheFirst_thenTheOthersAreRenumberedAndKeepTheirNames() {
        showRoute()
        repeat(2) { text(Strings.addAChild).performScrollTo().performClick() }
        typeName(1, "Άννα")
        typeName(2, "Ελένη")

        rule.onAllNodesWithContentDescription(Strings.removeChild.string())[0].performScrollTo().performClick()
        rule.waitForIdle()

        val child = Strings.child.string()
        text(LocalizedText.Verbatim("$child 1")).assertExists()
        text(LocalizedText.Verbatim("$child 2")).assertExists()
        rule.onAllNodesWithText("$child 3").assertCountEquals(0)
        nameFields()[0].assertTextContains("Άννα")
        nameFields()[1].assertTextContains("Ελένη")
    }

    @Test
    fun givenTheFieldsAndSwitches_whenShown_thenNoneIsMarkedForAutofill() {
        showRoute()
        text(Strings.addAChild).performScrollTo().performClick()
        val noData = SemanticsMatcher.expectValue(SemanticsProperties.ContentDataType, ContentDataType.None)

        nameFields().assertCountEquals(2)
        nameFields().assertAll(noData)
        // Two "Not born yet" rows and the partner.
        val switches = rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        switches.assertCountEquals(3)
        switches.assertAll(noData)
    }

    @Test
    fun givenABornChild_whenTurningOnNotBornYet_thenOnlyTheNameIsAskedAsANameOrNickname() {
        showRoute()
        text(Strings.dateOfBirth).assertExists()

        val notBorn = text(Strings.notBornYet)
        notBorn.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        notBorn.performClick()
        rule.waitForIdle()

        notBorn.assertIsOn()
        rule.onAllNodesWithText(Strings.dateOfBirth.string()).assertCountEquals(0)
        rule.onAllNodesWithText(Strings.boy.string()).assertCountEquals(0)
        rule.onAllNodesWithContentDescription(Strings.light.string()).assertCountEquals(0)
        nameFields()[0].assert(hasText(Strings.nameOrNickname.string()))
    }

    @Test
    fun givenTheDay_whenOpeningTheDialog_thenItIsTitledTomorrowIsOffAndOkSetsThePill() {
        showRoute()
        val pill = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(resources.configuration.locales[0])
        val row = rule.onNode(hasClickAction().and(hasText(Strings.dateOfBirth.string())))
        row.performScrollTo().assertHeightIsAtLeast(48.dp)
        text(LocalizedText.Verbatim(pill.format(TODAY))).performClick()
        rule.waitForIdle()

        rule.onNode(isDialog()).assertExists()
        // The calendar only, no "Switch to text input mode": the typing mode's field would start an autofill request.
        rule.onAllNodes(hasContentDescription("input mode", substring = true, ignoreCase = true)).assertCountEquals(0)
        rule.onAllNodesWithText(Strings.dateOfBirth.string()).assertCountEquals(2)
        // A day's cell reads its whole date, "Thursday, December 3, 2026": the emulator runs these tests in English.
        rule.onNode(hasText("December 3, 2026", substring = true).and(hasClickAction())).assertIsNotEnabled()
        rule.onNode(hasText("December 1, 2026", substring = true).and(hasClickAction())).performClick()
        text(Strings.ok).performClick()
        rule.waitForIdle()

        rule.onAllNodes(isDialog()).assertCountEquals(0)
        text(LocalizedText.Verbatim(pill.format(TODAY.minusDays(1)))).assertExists()
    }

    @Test
    fun givenABornChild_whenShown_thenFiveNamedSwatchesOneSelectedAndThePartnerOn() {
        showRoute()

        val swatches = AvatarSkin.entries.map { rule.onNodeWithContentDescription(it.title.string()) }
        swatches.forEach { it.assert(isRadioButton) }
        rule.onAllNodes(isSelected().and(hasContentDescriptionIn(AvatarSkin.entries))).assertCountEquals(1)
        rule.onNodeWithContentDescription(AvatarSkin.MEDIUM_LIGHT.title.string()).assertIsSelected()
        text(Strings.iHaveAPartner).performScrollTo().assertIsOn()
        text(Strings.boy).assertIsSelected()
    }

    @Test
    fun givenTheHeroStep_whenPressingTheBarsBack_thenTheFamilyIsKept() {
        showRoute()
        toHeroStep()

        rule.onNodeWithContentDescription(Strings.back.string()).performClick()
        rule.waitForIdle()

        text(Strings.welcomeHero).assertExists()
        nameFields()[0].assertTextContains("Νίκος")
    }

    @Test
    fun givenTheHeroStep_whenPressingTheSystemsBack_thenTheFamilyIsKept() {
        showRoute()
        toHeroStep()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()

        text(Strings.welcomeHero).assertExists()
        nameFields()[0].assertTextContains("Νίκος")
    }

    @Test
    fun givenTheHeroStep_whenChoosingAHero_thenTheCardsAreRadioButtonsAndStartIsEnabled() {
        showRoute()
        toHeroStep()
        listOf(HERO_TITLE.shown(), OTHER_TITLE.shown()).forEach { heroCard(it).assert(isRadioButton) }
        text(Strings.startTheAdventure).assertIsNotEnabled()

        heroCard(OTHER_TITLE.shown()).performScrollTo().performClick()
        rule.waitForIdle()

        heroCard(OTHER_TITLE.shown()).assertIsSelected()
        text(Strings.startTheAdventure).assertIsEnabled().performClick()
        rule.waitForIdle()
        assertEquals("h-cool", saves.single().heroClassID)
    }

    @Test
    fun givenNoError_whenASaveFails_thenTheErrorIsNewTextInTheSamePoliteLiveRegion() {
        val state = mutableStateOf(loaded(step = OnboardingStep.HERO, selectedHeroID = "h-super"))
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { OnboardingScreen(state.value, Recorder()) }
        }
        val region = rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        region.assertExists()
        // A node with no size isn't given to TalkBack: the empty region must have some.
        val bounds = region.fetchSemanticsNode().boundsInRoot
        assertTrue("$bounds", bounds.width > 0f && bounds.height > 0f)
        rule.onAllNodesWithText(Strings.saveFailed.string()).assertCountEquals(0)

        state.value = loaded(step = OnboardingStep.HERO, selectedHeroID = "h-super", error = Strings.saveFailed)
        rule.waitForIdle()

        region.assertTextEquals(Strings.saveFailed.string())
        text(Strings.startTheAdventure).assertIsEnabled()
    }

    @Test
    fun givenAFailedLoad_whenTappingTryAgain_thenItRetries() {
        val recorder = Recorder()
        showScreen(OnboardingViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain), recorder)

        text(Strings.contentFailedToLoad).assert(isHeading())
        rule.onAllNodes(hasClickAction()).assertCountEquals(1)
        text(Strings.tryAgain).performClick()
        assertEquals(listOf("retry"), recorder.calls)
    }

    @Test
    fun givenFontScale2_whenGoingThrough_thenContinueAndStartCanBeTappedAndTheHeroesAreOneColumn() {
        showRoute(fontScale = 2f)
        toHeroStep()

        val cards =
            listOf(
                HERO_TITLE.shown(),
                OTHER_TITLE.shown(),
            ).map { heroCard(it).fetchSemanticsNode().boundsInRoot }
        assertEquals(cards[0].left, cards[1].left)
        assertTrue(cards[0].top < cards[1].top)

        heroCard(OTHER_TITLE.shown()).performScrollTo().performClick()
        text(Strings.startTheAdventure).performClick()
        rule.waitForIdle()
        assertEquals(1, saves.size)
    }

    private fun hasContentDescriptionIn(skins: List<AvatarSkin>) =
        skins.map { hasContentDescription(it.title.string()) }.reduce { a, b -> a.or(b) }

    private fun loaded(
        step: OnboardingStep,
        selectedHeroID: String? = null,
        error: LocalizedText? = null,
    ) = OnboardingViewState.Loaded(
        step = step,
        children =
            listOf(
                ChildCardState(
                    UUID.randomUUID(),
                    1,
                    "Νίκος",
                    isBorn = true,
                    birthDay = TODAY,
                    gender = ChildGender.BOY,
                    skin = AvatarSkin.MEDIUM_LIGHT,
                    features = ChildFeatures.STANDARD,
                    companion = CompanionStage.BABY,
                ),
            ),
        canAddChild = true,
        canRemoveChild = false,
        canContinue = true,
        hasPartner = true,
        latestBirthDay = TODAY,
        heroes =
            listOf(
                HeroOption(
                    "h-super",
                    LocalizedText.Bilingual(HERO_TITLE.el, HERO_TITLE.en),
                    LocalizedText.Bilingual("Τα προλαβαίνει όλα.", "Gets it all done."),
                    HeroStyle.HERO,
                ),
            ),
        dadSkin = AvatarSkin.MEDIUM_LIGHT,
        selectedHeroID = selectedHeroID,
        isSaving = false,
        error = error,
    )

    /** Records each action by name. */
    private class Recorder : OnboardingActions {
        val calls = mutableListOf<String>()

        override fun retry() {
            calls += "retry"
        }

        override fun onForeground() = Unit

        override fun addChild() {
            calls += "addChild"
        }

        override fun setHasPartner(hasPartner: Boolean) = Unit

        override fun continueToHero() = Unit

        override fun backToChildren() {
            calls += "backToChildren"
        }

        override fun setDadSkin(skin: AvatarSkin) = Unit

        override fun selectHero(id: String) = Unit

        override fun finish() {
            calls += "finish"
        }

        override fun setName(
            id: UUID,
            name: String,
        ) = Unit

        override fun setBorn(
            id: UUID,
            born: Boolean,
        ) = Unit

        override fun pickBirthDay(
            id: UUID,
            day: LocalDate,
        ) = Unit

        override fun setGender(
            id: UUID,
            gender: ChildGender,
        ) = Unit

        override fun setSkinTone(
            id: UUID,
            skin: AvatarSkin,
        ) = Unit

        override fun removeChild(id: UUID) = Unit
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-02T12:00:00Z")
        val TODAY: LocalDate = LocalDate.of(2026, 12, 2)
        val HERO_TITLE = ContentText(el = "Σούπερ Μπαμπάς", en = "Super Dad")
        val OTHER_TITLE = ContentText(el = "Cool Μπαμπάς", en = "Cool Dad")

        val CATALOG =
            ContentCatalog(
                worlds = emptyList(),
                quests = emptyList(),
                bosses = emptyList(),
                firsts = emptyList(),
                heroClasses =
                    listOf(
                        HeroClass(
                            "h-super",
                            1,
                            HERO_TITLE,
                            ContentText(el = "Τα προλαβαίνει όλα.", en = "Gets it all done."),
                            look = "hero",
                        ),
                        HeroClass(
                            "h-cool",
                            2,
                            OTHER_TITLE,
                            ContentText(el = "Πάντα ψύχραιμος.", en = "Always calm."),
                            look = "cool",
                        ),
                    ),
            )
    }
}

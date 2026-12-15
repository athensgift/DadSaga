package app.dadsaga.presentation.hero

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.HeroOption
import app.dadsaga.presentation.shared.LookRow
import app.dadsaga.presentation.shared.MenuOption
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "Your hero" (ADR-0108 §5), with fixed states and a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class HeroSettingsScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val asked = mutableListOf<String>()

    private val actions =
        object : HeroSettingsActions {
            override fun selectHero(id: String) {
                asked += "hero $id"
            }

            override fun setSkinTone(skin: AvatarSkin) {
                asked += "skin $skin"
            }

            override fun selectOption(
                part: String,
                option: String,
            ) {
                asked += "$part $option"
            }
        }

    private fun row(
        part: String,
        title: String,
        vararg options: Pair<String, String>,
    ) = LookRow(part, Verbatim(title), options.map { MenuOption(it.first, Verbatim(it.second)) }, options[0].first)

    private val loaded =
        HeroSettingsViewState.Loaded(
            heroes =
                listOf(
                    HeroOption("hero", Verbatim("Hero Dad"), Verbatim("Tagline one"), HeroStyle.HERO),
                    HeroOption("cool", Verbatim("Cool Dad"), Verbatim("Tagline two"), HeroStyle.COOL),
                ),
            selectedHeroID = "cool",
            skin = AvatarSkin.MEDIUM,
            features = HeroFeatures(),
            looks =
                listOf(
                    row("hair", "Hair", "short" to "Short", "curly" to "Curly"),
                    row("hairColor", "Hair colour", "brown" to "Brown", "red" to "Red"),
                    row("beard", "Beard", "full" to "Full", "none" to "None"),
                    row("glasses", "Glasses", "none" to "No glasses", "round" to "Round"),
                ),
            error = null,
        )

    private fun show(state: HeroSettingsViewState) {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                HeroSettingsScreen(state, actions, onBack = { asked += "back" })
            }
        }
        rule.waitForIdle()
    }

    private fun lookRow(
        title: String,
        value: String,
    ) = rule.onNode(
        hasContentDescription(title) and
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value) and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList),
    )

    @Test
    fun givenTheLook_whenShown_thenEachRowReadsItsPartAndItsOption() {
        show(loaded)
        lookRow("Hair", "Short").assertExists()
        lookRow("Hair colour", "Brown").assertExists()
        lookRow("Beard", "Full").assertExists()
        lookRow("Glasses", "No glasses").assertExists().assert(hasClickAction())
    }

    @Test
    fun givenTheBeardsMenu_whenAnOptionIsChosen_thenItIsSent() {
        show(loaded)
        lookRow("Beard", "Full").performScrollTo().performClick()
        rule.onNodeWithText("None").assertIsDisplayed()
        rule
            .onNode(hasText("None") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
        rule.onNodeWithText("None").performClick()
        assertEquals(listOf("beard none"), asked)
    }

    @Test
    fun givenALookRow_whenItsMenuOpens_thenTalkBackHearsItExpandedThenCollapsed() {
        show(loaded)
        val row = lookRow("Hair", "Short")
        row
            .performScrollTo()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Collapse))
        row.performClick()
        rule.onNodeWithText("Curly").assertIsDisplayed()
        lookRow("Hair", "Short")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Expand))
    }

    @Test
    fun givenTheHeroes_whenShown_thenTheyAreRadioButtonsWithTheChosenSelected() {
        show(loaded)
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        rule.onNode(hasText("Cool Dad") and radio).performScrollTo().assertIsSelected()
        rule.onNode(hasText("Hero Dad") and radio).assertIsNotSelected().performClick()
        assertEquals(listOf("hero hero"), asked)
    }

    @Test
    fun givenNoProfile_whenShown_thenItSaysSoWithNoTryAgain() {
        show(HeroSettingsViewState.Failed(Strings.noProfileFound))
        rule.onNodeWithText(Strings.noProfileFound.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.tryAgain.string()).assertDoesNotExist()
        rule.onNodeWithText(Strings.yourHero.string()).assertIsDisplayed()
    }
}

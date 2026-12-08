package app.dadsaga.presentation.wardrobe

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.CardSymbol
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The wardrobe (ADR-0108 §6), with fixed states and a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class WardrobeScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val asked = mutableListOf<String>()

    private val actions =
        object : WardrobeActions {
            override fun select(
                slot: String,
                option: String,
            ) {
                asked += "$slot $option"
            }
        }

    private val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    private fun content(
        slots: List<WardrobeSlot>,
        emptyMessage: LocalizedText? = null,
    ) = WardrobeContent(
        heroStyle = HeroStyle.HERO,
        skin = AvatarSkin.MEDIUM,
        features = HeroFeatures(),
        gear = listOf(HeroItem.BURP_CLOTH),
        medals = 0,
        slots = slots,
        emptyMessage = emptyMessage,
    )

    private val care =
        WardrobeSlot(
            id = "care",
            title = Verbatim("Care"),
            symbol = CardSymbol.CARE,
            options =
                listOf(
                    WardrobeOption("automatic", Strings.automatic, Strings.theBestOne, isSelected = false, item = null),
                    WardrobeOption("hidden", Strings.nothing, null, isSelected = false, item = null),
                    WardrobeOption("burp", Verbatim("Burp cloth"), null, isSelected = true, item = HeroItem.BURP_CLOTH),
                ),
        )

    private fun show(state: WardrobeViewState) {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                WardrobeScreen(state, actions, onBack = { asked += "back" })
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun givenASlot_whenShown_thenEachOptionIsARadioButtonWithTheChosenSelected() {
        show(WardrobeViewState.Loaded(content(listOf(care))))
        rule.onNodeWithText("Care").assert(isHeading())
        rule.onNode(hasText("Burp cloth") and radio).performScrollTo().assertIsSelected()
        rule.onNode(hasText(Strings.automatic.string()) and radio).assertIsNotSelected()
        rule.onNode(hasText(Strings.nothing.string()) and radio).assertIsNotSelected()
    }

    @Test
    fun givenASlot_whenAnOptionIsTapped_thenTheSlotAndTheOptionAreSent() {
        show(WardrobeViewState.Loaded(content(listOf(care))))
        rule.onNode(hasText(Strings.nothing.string()) and radio).performScrollTo().performClick()
        assertEquals(listOf("care hidden"), asked)
    }

    @Test
    fun givenNothingEarned_whenShown_thenTheEmptyLineAndNoSlot() {
        show(WardrobeViewState.Loaded(content(emptyList(), Strings.heroEarningsEmpty)))
        rule.onNodeWithText(Strings.heroEarningsEmpty.string()).assertIsDisplayed()
        rule.onAllNodes(radio).assertCountEquals(0)
    }

    @Test
    fun givenTheWardrobe_whenShown_thenNoXPIsMentioned() {
        show(WardrobeViewState.Loaded(content(listOf(care))))
        rule.onAllNodesWithText("XP", substring = true).assertCountEquals(0)
    }
}

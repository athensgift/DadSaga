package app.dadsaga.presentation.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Settings' list (ADR-0108 §3), with a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class SettingsScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val opened = mutableListOf<SettingsRow>()

    private val actions =
        object : SettingsActions {
            override fun open(row: SettingsRow) {
                opened += row
            }

            override fun closePage() = Unit
        }

    private val rows = listOf(Strings.yourHero, Strings.wardrobe, Strings.myFamily)

    private fun show(fontScale: Float = 1f) {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) { SettingsScreen(actions) }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun givenTheList_whenShown_thenTheTitleAndTheSectionAreHeadings() {
        show()
        rule.onNodeWithText(Strings.settings.string()).assert(isHeading())
        rule.onNodeWithText(Strings.heroFamily.string()).assert(isHeading())
    }

    @Test
    fun givenTheList_whenShown_thenThreeButtonRowsInIOSOrder() {
        show()
        val tops =
            rows.map { title ->
                val row = rule.onNodeWithText(title.string())
                row.assert(hasClickAction()).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                row.fetchSemanticsNode().boundsInRoot.top
            }
        assertTrue(tops.zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun givenTheList_whenARowIsTapped_thenItOpensThatRow() {
        show()
        rule.onNodeWithText(Strings.wardrobe.string()).performClick()
        rule.onNodeWithText(Strings.myFamily.string()).performClick()
        rule.onNodeWithText(Strings.yourHero.string()).performClick()
        assertEquals(listOf(SettingsRow.WARDROBE, SettingsRow.FAMILY, SettingsRow.HERO), opened)
    }

    @Test
    fun givenTheList_whenShown_thenTheRowsSymbolsAndChevronsAreHiddenFromTalkBack() {
        show()
        // Each row reads its title alone: no image node of its own, and no description beside the title.
        rows.forEach { title ->
            rule
                .onNodeWithText(title.string())
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        }
        rule.onAllNodesWithContentDescription("", substring = true).assertCountEquals(0)
    }

    @Test
    fun givenTheLargestText_whenShown_thenEveryRowStillShows() {
        show(fontScale = 2f)
        rows.forEach { rule.onNodeWithText(it.string()).assertIsDisplayed() }
    }
}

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
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.AppearanceChoice
import app.dadsaga.presentation.shared.PreferencesChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Settings' list (ADR-0108 §3, ADR-0109 §6), with recorders. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class SettingsScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val opened = mutableListOf<SettingsRow>()
    private val calls = mutableListOf<String>()
    private var mailOpens = false
    private val linked = mutableListOf<String>()

    private val actions =
        object : SettingsActions {
            override fun open(row: SettingsRow) {
                opened += row
            }

            override fun closePage() = Unit

            override fun setLanguage(choice: LanguageChoice) {
                calls += "language $choice"
            }

            override fun setAppearance(choice: AppearanceChoice) {
                calls += "appearance $choice"
            }

            override fun setHapticsEnabled(isEnabled: Boolean) {
                calls += "haptics $isEnabled"
            }

            override fun askToStartOver() {
                calls += "ask"
            }

            override fun cancelStartOver() {
                calls += "cancel"
            }

            override fun startOver() {
                calls += "start over"
            }

            override fun mailFailed() {
                calls += "mail failed"
            }

            override fun closeMailFallback() {
                calls += "close fallback"
            }
        }

    private val links =
        object : SettingsLinks {
            override fun contact(mail: ContactMail): Boolean {
                linked += "mail ${mail.address}"
                return mailOpens
            }

            override fun open(url: String) {
                linked += url
            }

            override fun rate(listing: PlayListing) {
                linked += "rate ${listing.packageName}"
            }

            override fun tellAFriend(listing: PlayListing) {
                linked += "share ${listing.packageName}"
            }

            override fun openNotificationSettings() {
                linked += "notifications"
            }
        }

    private val content =
        SettingsContent.of(
            AppInfo(
                version = "0.1.0",
                build = "1",
                androidRelease = "16",
                feedbackAddress = "hello@dadsaga.app",
                privacyPolicy =
                    LocalizedText.Bilingual(
                        el = "https://dadsaga.app/el/privacy/",
                        en = "https://dadsaga.app/privacy/",
                    ),
                packageName = "app.dadsaga",
            ),
        )

    private val rows = listOf(Strings.yourHero, Strings.wardrobe, Strings.myFamily)

    private fun show(
        fontScale: Float = 1f,
        state: SettingsViewState = SettingsViewState(),
        preferences: PreferencesChoice = PreferencesChoice(),
    ) {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) {
                    SettingsScreen(state, preferences, content, actions, links)
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun givenTheList_whenShown_thenTheTitleAndTheSectionsAreHeadingsInIOSOrder() {
        show()
        rule.onNodeWithText(Strings.settings.string()).assert(isHeading())
        val tops =
            SECTIONS.map { title ->
                val heading = rule.onNodeWithText(title.string())
                heading.assert(isHeading())
                // Not `boundsInRoot`, which is clipped: the last sections are below the window.
                heading.fetchSemanticsNode().positionInRoot.y
            }
        assertTrue(tops.zipWithNext().all { (a, b) -> a < b })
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
        rule.onNodeWithText(Strings.exportAndImport.string()).performScrollTo().performClick()
        assertEquals(listOf(SettingsRow.WARDROBE, SettingsRow.FAMILY, SettingsRow.HERO, SettingsRow.DATA), opened)
    }

    @Test
    fun givenThePreferences_whenTheWeeklyReminderIsTapped_thenItsPageOpensFromTheRowAfterHaptics() {
        show()
        val haptics = rule.onNodeWithText(Strings.haptics.string()).fetchSemanticsNode().boundsInRoot
        val row = rule.onNodeWithText(Strings.weeklyReminder.string())
        val hero = rule.onNodeWithText(Strings.heroFamily.string()).fetchSemanticsNode().boundsInRoot
        val bounds = row.fetchSemanticsNode().boundsInRoot
        assertTrue(haptics.top < bounds.top && bounds.top < hero.top)
        row.performClick()
        assertEquals(listOf(SettingsRow.REMINDER), opened)
    }

    @Test
    fun givenTheList_whenShown_thenTheRowsSymbolsAndChevronsAreHiddenFromTalkBack() {
        show()
        // Each row reads its title alone: no image node of its own, and no description beside the title. The two menu
        // rows are one node each, named by their title.
        rows.forEach { title ->
            rule
                .onNodeWithText(title.string())
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        }
        rule.onAllNodesWithContentDescription("", substring = true).assertCountEquals(2)
    }

    @Test
    fun givenGreekSet_whenShown_thenTheLanguageRowIsADropdownListSayingGreek() {
        show(state = SettingsViewState(language = LanguageChoice.GREEK))
        rule
            .onNodeWithContentDescription(Strings.language.string())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Ελληνικά"))
    }

    @Test
    fun givenTheAppearanceMenu_whenChoosingDark_thenTheChoiceIsSent() {
        show()
        rule.onNodeWithContentDescription(Strings.appearance.string()).performClick()
        rule.onNodeWithText(Strings.dark.string()).performClick()
        assertEquals(listOf("appearance DARK"), calls)
    }

    @Test
    fun givenHapticsOn_whenTheRowIsTapped_thenItIsASwitchTurnedOff() {
        show()
        rule
            .onNodeWithText(Strings.haptics.string())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertIsOn()
            .performClick()
        assertEquals(listOf("haptics false"), calls)
    }

    @Test
    fun givenNoEmailApp_whenContactingUs_thenTheFallbackIsAsked() {
        show()
        rule.onNodeWithText(Strings.contactUs.string()).performScrollTo().performClick()
        assertEquals(listOf("mail hello@dadsaga.app"), linked)
        assertEquals(listOf("mail failed"), calls)
    }

    @Test
    fun givenTheSupportAndAboutRows_whenTapped_thenTheyOpenTheListingAndThePolicyInTheLanguageShown() {
        show()
        rule.onNodeWithText(Strings.rateDadsaga.string()).performScrollTo().performClick()
        rule.onNodeWithText(Strings.tellAFriend.string()).performScrollTo().performClick()
        rule.onNodeWithText(Strings.privacyPolicy.string()).performScrollTo().performClick()
        val policy =
            LocalizedText.Bilingual(
                el = "https://dadsaga.app/el/privacy/",
                en = "https://dadsaga.app/privacy/",
            )
        assertEquals(listOf("rate app.dadsaga", "share app.dadsaga", policy.string()), linked)
    }

    @Test
    fun givenTheQuestion_whenDeletingEverything_thenStartOverIsSent() {
        show(state = SettingsViewState(isConfirmingStartOver = true))
        rule.onNodeWithText(Strings.startOverMessage.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.deleteEverything.string()).performClick()
        assertEquals(listOf("start over"), calls)
    }

    @Test
    fun givenAFailedDeletion_whenShown_thenItsSentenceIsUnderTheRow() {
        show(state = SettingsViewState(errorMessage = Strings.deleteFailedNothingChanged))
        rule.onNodeWithText(Strings.deleteFailedNothingChanged.string()).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(Strings.startOverFooter.string()).assertDoesNotExist()
    }

    @Test
    fun givenTheLargestText_whenShown_thenEveryRowStillShows() {
        show(fontScale = 2f)
        (
            rows +
                listOf(
                    Strings.language,
                    Strings.haptics,
                    Strings.contactUs,
                    Strings.version,
                    Strings.startOver,
                )
        ).forEach {
            rule.onNodeWithText(it.string(), useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        }
    }

    private companion object {
        /** Settings' section headings, in iOS's order. */
        val SECTIONS = listOf(Strings.preferences, Strings.heroFamily, Strings.yourData, Strings.support, Strings.about)
    }
}

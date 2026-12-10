package app.dadsaga.presentation.reminder

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.domain.Weekday
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.MenuOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek

/**
 * The weekly reminder's page (ADR-0111 §8), with a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class ReminderSettingsScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val calls = mutableListOf<String>()

    private val actions =
        object : ReminderSettingsActions {
            override fun setEnabled(isEnabled: Boolean) {
                calls += "enabled $isEnabled"
            }

            override fun setWeekday(weekday: Int) {
                calls += "weekday $weekday"
            }

            override fun setTime(
                hour: Int,
                minute: Int,
            ) {
                calls += "time $hour:$minute"
            }
        }

    private val on =
        ReminderSettingsViewState(
            isLoaded = true,
            isEnabled = true,
            weekdays =
                DayOfWeek.entries.map { MenuOption(Weekday.number(it).toString(), LocalizedText.WeekdayName(it)) },
        )

    private fun show(
        state: ReminderSettingsViewState,
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DadSagaTheme(darkTheme = false, increasedContrast = false) {
                    ReminderSettingsScreen(
                        state,
                        actions,
                        onBack = { calls += "back" },
                        onOpenPhoneSettings = { calls += "phone settings" },
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun givenItIsOff_whenShown_thenOnlyTheSwitchAndTheExplainerShow() {
        show(on.copy(isEnabled = false))

        rule.onNodeWithText(Strings.reminderSettingsExplainer.string()).assertIsDisplayed()
        rule.onNodeWithContentDescription(Strings.day.string()).assertDoesNotExist()
        rule.onNodeWithText(Strings.time.string()).assertDoesNotExist()
        rule
            .onNodeWithText(Strings.thisWeeksQuest.string())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertIsOff()
            .performClick()
        assertEquals(listOf("enabled true"), calls)
    }

    @Test
    fun givenItIsOn_whenShown_thenTheSwitchTheDayAndTheTimeAreInOrder() {
        show(on)

        val toggle = rule.onNodeWithText(Strings.thisWeeksQuest.string()).assertIsOn()
        val day =
            rule
                .onNodeWithContentDescription(Strings.day.string())
                .assert(
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.StateDescription,
                        LocalizedText.WeekdayName(DayOfWeek.SATURDAY).string(),
                    ),
                )
        val time =
            rule
                .onNodeWithText(Strings.time.string())
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .assert(hasText("10:00", substring = true))
        val tops = listOf(toggle, day, time).map { it.fetchSemanticsNode().boundsInRoot.top }
        assertTrue(tops.zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun givenTheDayMenu_whenChoosingMonday_thenItsNumberIsSent() {
        show(on)
        rule.onNodeWithContentDescription(Strings.day.string()).performClick()
        rule.onNodeWithText(LocalizedText.WeekdayName(DayOfWeek.MONDAY).string()).performClick()
        assertEquals(listOf("weekday 2"), calls)
    }

    @Test
    fun givenTheTimeDialog_whenCancelledOrConfirmed_thenOnlyOkSendsTheTime() {
        show(on)
        rule.onNodeWithText(Strings.time.string()).performClick()
        rule.onNode(hasText(Strings.time.string()) and hasAnyAncestor(isDialog())).assertIsDisplayed()
        rule.onNodeWithText(Strings.cancel.string()).performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(emptyList<String>(), calls)

        rule.onNodeWithText(Strings.time.string()).performClick()
        rule.onNodeWithText(Strings.ok.string()).performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(listOf("time 10:0"), calls)
    }

    @Test
    fun givenNotificationsAreOff_whenShown_thenTheCalmLineIsPoliteAndOpensThePhonesSettings() {
        show(on.copy(deniedMessage = Strings.notificationsOffInPhoneSettings), fontScale = 2f)

        rule
            .onNodeWithText(Strings.notificationsOffInPhoneSettings.string())
            .performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        rule.onNodeWithText(Strings.openPhoneSettings.string()).performScrollTo().performClick()
        assertEquals(listOf("phone settings"), calls)
    }
}

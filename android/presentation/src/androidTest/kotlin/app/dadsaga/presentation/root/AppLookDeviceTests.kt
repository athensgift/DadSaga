package app.dadsaga.presentation.root

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.DarkMode
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.window.Dialog
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.designsystem.LocalHapticsEnabled
import app.dadsaga.presentation.shared.AppearanceChoice
import app.dadsaga.presentation.shared.PreferencesChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The dad's look and haptics applied where the app draws (ADR-0109 §4). Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class AppLookDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var lightGround = Color.Unspecified
    private var darkGround = Color.Unspecified

    @Test
    fun givenADarkPhone_whenLightIsChosen_thenTheLightGroundIsDrawn_andALightPhoneWithDarkTheDark() {
        var phoneDark by mutableStateOf(true)
        var choice by mutableStateOf(AppearanceChoice.LIGHT)
        var ground = Color.Unspecified
        rule.setContent {
            DadSagaTheme(darkTheme = false) { lightGround = DSColor.background }
            DadSagaTheme(darkTheme = true) { darkGround = DSColor.background }
            DeviceConfigurationOverride(DeviceConfigurationOverride.DarkMode(phoneDark)) {
                AppLook(PreferencesChoice(choice)) { ground = DSColor.background }
            }
        }
        rule.waitForIdle()
        assertEquals(lightGround, ground)

        rule.runOnIdle {
            phoneDark = false
            choice = AppearanceChoice.DARK
        }
        rule.waitForIdle()
        assertEquals(darkGround, ground)
    }

    @Test
    fun givenAutomatic_whenThePhoneChangesItsMode_thenTheGroundFollows() {
        var phoneDark by mutableStateOf(false)
        var ground = Color.Unspecified
        rule.setContent {
            DadSagaTheme(darkTheme = false) { lightGround = DSColor.background }
            DadSagaTheme(darkTheme = true) { darkGround = DSColor.background }
            DeviceConfigurationOverride(DeviceConfigurationOverride.DarkMode(phoneDark)) {
                AppLook(PreferencesChoice(AppearanceChoice.SYSTEM)) { ground = DSColor.background }
            }
        }
        rule.waitForIdle()
        assertEquals(lightGround, ground)

        rule.runOnIdle { phoneDark = true }
        rule.waitForIdle()
        assertEquals(darkGround, ground)
    }

    @Test
    fun givenHapticsOff_whenADialogIsDrawn_thenItsHapticsAreOffToo() {
        var inside = true
        var inDialog = true
        rule.setContent {
            AppLook(PreferencesChoice(isHapticsEnabled = false)) {
                inside = LocalHapticsEnabled.current
                Dialog(onDismissRequest = {}) { inDialog = LocalHapticsEnabled.current }
            }
        }
        rule.waitForIdle()
        assertFalse(inside)
        assertFalse(inDialog)
    }
}

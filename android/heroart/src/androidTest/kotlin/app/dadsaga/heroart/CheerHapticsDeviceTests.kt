package app.dadsaga.heroart

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.designsystem.LocalHapticsEnabled
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The dad's cheer haptic (ADR-0100 §7): a key tap once per cheer that starts, tapped or triggered, nothing for a tap
 * during a cheer or with haptics off, none for a trigger where home plays it itself, and none ever from a child. A
 * recorder stands in for the phone, whose emulator plays nothing. Run by hand on the emulator:
 * `./gradlew :heroart:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class CheerHapticsDeviceTests {
    @get:Rule
    val rule = stillComposeRule()

    private val haptics = RecordingHaptics()
    private var trigger by mutableIntStateOf(0)

    private fun draw(
        child: Boolean = false,
        enabled: Boolean = true,
        hapticOnTrigger: Boolean = true,
    ) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics, LocalHapticsEnabled provides enabled) {
                    if (child) {
                        ChildAvatar(
                            ChildStage.TODDLER,
                            ChildGender.GIRL,
                            AvatarSkin.MEDIUM,
                            Modifier.testTag(TAG),
                            size = SIZE.dp,
                            cheerTrigger = trigger,
                        )
                    } else {
                        HeroAvatar(
                            HeroStyle.HERO,
                            Modifier.testTag(TAG),
                            size = SIZE.dp,
                            cheerTrigger = trigger,
                            hapticOnTrigger = hapticOnTrigger,
                        )
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun tap() {
        rule.onNodeWithTag(TAG).performTouchInput { click() }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun afterTheCheer() = rule.mainClock.advanceTimeBy(AFTER_CHEER_MILLIS)

    @Test
    fun givenTheDad_whenTappedTwiceDuringOneCheerThenAgainAfterIt_thenAKeyTapPlaysForEachCheerOnly() {
        draw()

        tap()
        tap()
        assertEquals(listOf(HapticFeedbackType.VirtualKey), haptics.played)

        afterTheCheer()
        tap()
        assertEquals(listOf(HapticFeedbackType.VirtualKey, HapticFeedbackType.VirtualKey), haptics.played)
    }

    @Test
    fun givenTheDad_whenHisTriggerRises_thenAKeyTapPlays() {
        draw()

        trigger = 1
        rule.mainClock.advanceTimeByFrame()

        assertEquals(listOf(HapticFeedbackType.VirtualKey), haptics.played)
    }

    @Test
    fun givenHomesDad_whenHisTriggerRises_thenNothingPlaysAndATapStillDoes() {
        draw(hapticOnTrigger = false)

        trigger = 1
        rule.mainClock.advanceTimeByFrame()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)

        afterTheCheer()
        tap()
        assertEquals(listOf(HapticFeedbackType.VirtualKey), haptics.played)
    }

    @Test
    fun givenHapticsOff_whenTheDadCheers_thenNothingPlays() {
        draw(enabled = false)

        tap()
        afterTheCheer()
        trigger = 1
        rule.mainClock.advanceTimeByFrame()

        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }

    @Test
    fun givenAChild_whenTappedOrTriggered_thenNothingPlays() {
        draw(child = true)

        tap()
        afterTheCheer()
        trigger = 1
        rule.mainClock.advanceTimeByFrame()

        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }
}

/** What the avatars asked the phone to play. */
private class RecordingHaptics : HapticFeedback {
    val played = mutableListOf<HapticFeedbackType>()

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        played += hapticFeedbackType
    }
}

private const val TAG = "avatar"
private const val SIZE = 200

/** Past the cheer's 450 ms. */
private const val AFTER_CHEER_MILLIS = 600L

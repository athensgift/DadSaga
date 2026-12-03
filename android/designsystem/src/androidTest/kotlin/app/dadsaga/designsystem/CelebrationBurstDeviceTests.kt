package app.dadsaga.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The celebration's burst with the system's animations off (ADR-0100 §8, §11): it draws nothing and says nothing to
 * TalkBack, as iOS's under Reduce Motion. Run by hand on the emulator:
 * `./gradlew :designsystem:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class CelebrationBurstDeviceTests {
    @get:Rule
    val rule = createComposeRule(ComposeUiTestConfig(effectContext = AnimationsOff))

    @Test
    fun givenAnimationsOff_whenTheBurstWouldHavePlayed_thenNothingIsDrawnAndItHasNoSemantics() {
        rule.mainClock.autoAdvance = false
        rule.setContent { Burst() }
        rule.mainClock.advanceTimeBy(HALFWAY_MILLIS)

        val pixels = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        val ground = pixels[0, 0]
        for (x in 0 until pixels.width step STEP) {
            for (y in 0 until pixels.height step STEP) assertEquals("at $x, $y", ground, pixels[x, y])
        }
        // The box with the tag is the test's own; the burst adds no node and says nothing.
        val box = rule.onNodeWithTag(TAG, useUnmergedTree = true)
        box.onChildren().assertCountEquals(0)
        val config = box.fetchSemanticsNode().config
        for (key in listOf(SemanticsProperties.ContentDescription, SemanticsProperties.Text)) {
            assertFalse("the burst says ${key.name}", key in config)
        }
    }
}

/**
 * The burst with animations on: halfway through, the boss tint is drawn around the centre; by the end, nothing again.
 */
@RunWith(AndroidJUnit4::class)
class CelebrationBurstMotionDeviceTests {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun givenAnimationsOn_whenTheBurstPlays_thenItDrawsHalfwayAndNothingOnceItEnds() {
        rule.mainClock.autoAdvance = false
        rule.setContent { Burst() }
        rule.mainClock.advanceTimeBy(HALFWAY_MILLIS)
        rule.waitForIdle()

        val halfway = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        val ground = halfway[0, 0]
        var drawn = 0
        for (x in 0 until halfway.width) {
            for (y in 0 until halfway.height) if (halfway[x, y] != ground) drawn += 1
        }
        assertTrue("the burst drew $drawn pixels halfway", drawn > 0)

        rule.mainClock.advanceTimeBy(END_MILLIS)
        val after = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        for (x in 0 until after.width step STEP) {
            for (y in 0 until after.height step STEP) assertEquals("at $x, $y", after[0, 0], after[x, y])
        }
    }
}

/** On a white ground of its own, so the capture holds the burst alone. */
@Composable
private fun Burst() {
    DadSagaTheme(darkTheme = false, increasedContrast = false) {
        Box(Modifier.testTag(TAG).size(SIDE.dp).background(Color.White)) {
            CelebrationBurst(Color.Red, Modifier.size(SIDE.dp), radius = RADIUS.dp)
        }
    }
}

private object AnimationsOff : MotionDurationScale {
    override val scaleFactor = 0f
}

private const val TAG = "burst"
private const val SIDE = 300
private const val RADIUS = 120

/** 0.45 s of 0.9: the ring and the sparkles at full strength. */
private const val HALFWAY_MILLIS = 450L
private const val END_MILLIS = 1_000L
private const val STEP = 4

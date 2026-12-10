package app.dadsaga.heroart

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.heroart.art.ArtVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * The avatars moving, with the system's animations on, on the test's clock (ADR-0095): they grow in, idle, and spring
 * into a cheer and back. Run by hand on the emulator: `./gradlew :heroart:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class AvatarMotionDeviceTests {
    @get:Rule
    val rule = createComposeRule()

    private var trigger by mutableIntStateOf(0)
    private var held by mutableStateOf(false)

    @Before
    fun stopTheClock() {
        rule.mainClock.autoAdvance = false
    }

    private fun capture(tag: String = TAG): PixelMap = rule.onNodeWithTag(tag).captureToImage().toPixelMap()

    private fun drawDad() =
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                HeroAvatar(HeroStyle.HERO, Modifier.testTag(TAG), size = SIZE)
            }
        }

    private fun drawKid() =
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                HoldingAvatars({ held }) {
                    ChildAvatar(
                        ChildStage.KID,
                        ChildGender.BOY,
                        AvatarSkin.MEDIUM,
                        Modifier.testTag(TAG),
                        size = SIZE,
                        cheerTrigger = trigger,
                    )
                }
            }
        }

    @Test
    fun givenSuperDad_whenHeFirstAppears_thenHeGrowsInFromNothing() {
        val forehead =
            HeroFigureArt
                .figure(
                    HeroStyle.HERO,
                    AvatarSkin.MEDIUM_LIGHT,
                    HeroFeatures(hairColor = AvatarSkin.MEDIUM_LIGHT.naturalHair),
                    HeroEquipment(emptyList(), 0),
                    HeroPose.REST,
                    isCheering = false,
                ).at(listOf("body", "head"), HeroFigureArt.CANVAS, ArtVector(0.0, FOREHEAD_Y))
        drawDad()
        rule.mainClock.advanceTimeByFrame()
        val first = capture()
        assertEquals("not there yet", first[0, 0], first.at(forehead, HeroFigureArt.CANVAS))

        rule.mainClock.advanceTimeBy(GROWN_MILLIS)
        val grown = capture()
        assertNotEquals("grown in", grown[0, 0], grown.at(forehead, HeroFigureArt.CANVAS))
    }

    @Test
    fun givenSuperDadGrownIn_whenTheClockRuns_thenHeIdles() {
        drawDad()
        rule.mainClock.advanceTimeBy(GROWN_MILLIS)
        val first = capture()
        rule.mainClock.advanceTimeBy(IDLE_MILLIS)
        val later = capture()
        assertFalse("he moved", first.buffer.contentEquals(later.buffer))
    }

    @Test
    fun givenSuperDadIdling_whenHeIsHeld_thenHeStandsStillAndGoesOnFromThatPose() {
        drawHoldingDad()
        rule.mainClock.advanceTimeBy(GROWN_MILLIS)

        held = true
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertHoldsThenGoesOn()
    }

    @Test
    fun givenAHold_whenSuperDadFirstAppears_thenHeGrowsInAndGoesOnFromThePoseHeHeld() {
        held = true
        drawHoldingDad()
        rule.mainClock.advanceTimeBy(GROWN_MILLIS)

        assertHoldsThenGoesOn()
    }

    private fun drawHoldingDad() =
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                HoldingAvatars({ held }) { HeroAvatar(HeroStyle.HERO, Modifier.testTag(TAG), size = SIZE) }
            }
        }

    /** Held, he doesn't move; let go, the first pose that differs is a frame's step away, not [IDLE_MILLIS] of idle. */
    private fun assertHoldsThenGoesOn() {
        val holding = capture()
        rule.mainClock.advanceTimeBy(IDLE_MILLIS)
        assertTrue("he holds", holding.buffer.contentEquals(capture().buffer))

        held = false
        var next = capture()
        var frames = 0
        while (holding.buffer.contentEquals(next.buffer) && frames < RESUME_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            next = capture()
            frames++
        }
        assertFalse("he goes on", holding.buffer.contentEquals(next.buffer))
        rule.mainClock.advanceTimeBy(IDLE_MILLIS)
        val step = difference(holding, next)
        val idle = difference(holding, capture())
        assertTrue("with no jump: $step of $idle", step * JUMP < idle)
    }

    @Test
    fun givenAHold_whenOneOfTwoLeavesAndReturns_thenTheyAreInStep() {
        var both by mutableStateOf(true)
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                HoldingAvatars({ held }) {
                    Row {
                        HeroAvatar(HeroStyle.HERO, Modifier.testTag(TAG), size = PAIR_SIZE)
                        if (both) HeroAvatar(HeroStyle.HERO, Modifier.testTag(OTHER_TAG), size = PAIR_SIZE)
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(GROWN_MILLIS)
        held = true
        rule.mainClock.advanceTimeBy(IDLE_MILLIS)
        val holding = capture(OTHER_TAG)
        both = false
        rule.mainClock.advanceTimeBy(IDLE_MILLIS)
        both = true
        rule.mainClock.advanceTimeBy(GROWN_MILLIS)
        assertTrue("the pose he left", holding.buffer.contentEquals(capture(OTHER_TAG).buffer))

        held = false
        rule.mainClock.advanceTimeBy(IDLE_MILLIS)
        // Not to the pixel: the two are rasterized at different places.
        val apart = difference(capture(), capture(OTHER_TAG))
        val idle = difference(holding, capture(OTHER_TAG))
        assertTrue("in step afterwards: $apart of $idle", apart * JUMP < idle)
    }

    @Test
    fun givenAKidGrownIn_whenTheTriggerRises_thenItSpringsIntoTheCheerAndBack() = assertCheers()

    @Test
    fun givenAHold_whenTheTriggerRises_thenTheKidCheersAllTheSame() {
        held = true
        assertCheers()
    }

    private fun assertCheers() {
        // The shadow narrows from 40 to 26 when cheering and ignores the pose, so the idle doesn't move it.
        val edge = ArtVector(ChildFigureArt.CANVAS.width / 2 + SHADOW_EDGE_X, ChildFigureArt.CANVAS.height / 2 + 54)
        drawKid()
        rule.mainClock.advanceTimeBy(GROWN_MILLIS)
        val ground = capture()[0, 0]

        trigger = 1
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        assertNotEquals("still springing: the shadow is wide yet", ground, capture().at(edge, ChildFigureArt.CANVAS))

        rule.mainClock.advanceTimeBy(SPRUNG_MILLIS)
        assertEquals("cheering: the shadow is narrow", ground, capture().at(edge, ChildFigureArt.CANVAS))

        rule.mainClock.advanceTimeBy(GROWN_MILLIS)
        assertNotEquals("back at rest", ground, capture().at(edge, ChildFigureArt.CANVAS))
    }

    /** How far apart the two are, over every pixel's channels. */
    private fun difference(
        a: PixelMap,
        b: PixelMap,
    ): Long =
        a.buffer.indices.sumOf { i ->
            CHANNELS.sumOf { abs((a.buffer[i] shr it and 0xFF) - (b.buffer[i] shr it and 0xFF)).toLong() }
        }

    private companion object {
        const val TAG = "avatar"
        const val OTHER_TAG = "other"
        val SIZE = 320.dp
        val PAIR_SIZE = 160.dp
        const val FOREHEAD_Y = -33.0
        const val SHADOW_EDGE_X = 17.5

        /** Long past the growing in's spring (and a child's 100 ms delay). */
        const val GROWN_MILLIS = 1500L

        /** Super Dad's hover moves him 5 units over the bob's 2.9 s wave. */
        const val IDLE_MILLIS = 700L

        const val RESUME_FRAMES = 10

        /** One frame's step changes far less than [IDLE_MILLIS] of idle. */
        const val JUMP = 4

        /** Blue, green and red in an ARGB pixel. */
        val CHANNELS = listOf(0, 8, 16)

        /** Past the cheer spring's first peak (168 ms), inside its 450 ms. */
        const val SPRUNG_MILLIS = 250L
    }
}

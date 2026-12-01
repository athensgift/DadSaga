package app.dadsaga.heroart

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtTransform
import app.dadsaga.heroart.art.ArtVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The renderer's pixels at points the model gives, through the same [ArtTransform] it draws with (ADR-0093 §7), and
 * the avatar's TalkBack node. Run by hand on the emulator: `./gradlew :heroart:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class HeroAvatarDeviceTests {
    @get:Rule
    val rule = stillComposeRule()

    private fun assertColor(
        pixels: PixelMap,
        point: ArtVector,
        pair: ColorPair,
        dark: Boolean = false,
        tolerance: Int = TOLERANCE,
    ) = assertColor(pixels, point, HeroFigureArt.CANVAS, pair, dark, tolerance)

    private fun PixelMap.at(point: ArtVector) = at(point, HeroFigureArt.CANVAS)

    private fun ArtNode.at(
        path: List<String>,
        point: ArtVector = ArtVector.ZERO,
    ) = at(path, HeroFigureArt.CANVAS, point)

    private fun capture(
        dark: Boolean = false,
        content: @Composable () -> Unit,
    ): PixelMap {
        rule.setContent { DadSagaTheme(darkTheme = dark, increasedContrast = false, content = content) }
        return rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
    }

    private fun figure(
        style: HeroStyle,
        features: HeroFeatures = HeroFeatures.STANDARD,
        items: List<HeroItem> = emptyList(),
        isCheering: Boolean = false,
    ): ArtNode =
        HeroFigureArt.figure(
            style,
            AvatarSkin.MEDIUM_LIGHT,
            features,
            HeroEquipment(items),
            HeroPose.REST,
            isCheering,
        )

    @Composable
    private fun Figure(
        style: HeroStyle,
        features: HeroFeatures = HeroFeatures.STANDARD,
        items: List<HeroItem> = emptyList(),
        isCheering: Boolean = false,
    ) {
        HeroFigure(
            style,
            AvatarSkin.MEDIUM_LIGHT,
            features,
            HeroEquipment(items),
            HeroPose.REST,
            isCheering,
            Modifier.testTag(TAG).size(width = SIZE * HeroAvatarDefaults.ASPECT_RATIO.toFloat(), height = SIZE),
        )
    }

    @Test
    fun givenSuperDadAtRest_whenDrawn_thenTheFaceIsSkinTheShoesGoldThePupilsInkAndAboveTheHeadEmpty() {
        val node = figure(HeroStyle.HERO)
        val pixels = capture { Figure(HeroStyle.HERO) }
        assertColor(
            pixels,
            node.at(listOf("body", "head"), ArtVector(0.0, FOREHEAD_Y)),
            AvatarSkin.MEDIUM_LIGHT.basePair,
        )
        for (side in listOf("left", "right")) {
            assertColor(pixels, node.at(listOf("body", "legs", "shoe.$side")), HeroInk.GOLD.pair)
            assertColor(pixels, node.at(listOf("body", "head", "eye.$side", "pupil")), HeroInk.INK.pair)
        }
        // The capture holds the window's ground too: above the head is the corner's colour, which nothing covers.
        val above = node.at(emptyList(), ArtVector(0.0, ABOVE_HEAD_Y))
        assertEquals(pixels[0, 0], pixels.at(above))
    }

    @Test
    fun givenSuperDadCheering_whenDrawn_thenTheRightHandIsSkinRaisedBesideTheHead() {
        val node = figure(HeroStyle.HERO, isCheering = true)
        val hand = node.at(listOf("body", "arm.right", "hand", "palm"))
        val face = node.at(listOf("body", "head", "face"))
        // Turned −150°, anticlockwise, the right arm rises outward; clockwise it would cross the face.
        assertTrue("the hand ${hand.y} is above the face's centre ${face.y}", hand.y < face.y)
        assertTrue("the hand ${hand.x} is right of the face ${face.x}", hand.x > face.x + FACE_RADIUS)
        val pixels = capture { Figure(HeroStyle.HERO, isCheering = true) }
        assertColor(pixels, hand, AvatarSkin.MEDIUM_LIGHT.basePair)
    }

    @Test
    fun givenDarkMode_whenTheBrownHairIsDrawn_thenItIsItsDarkValue() {
        val node = figure(HeroStyle.HERO)
        val pixels = capture(dark = true) { Figure(HeroStyle.HERO) }
        assertColor(pixels, node.at(listOf("body", "head"), HAIR_POINT), HeroFeatures.HairColor.BROWN.pair, dark = true)
    }

    @Test
    fun givenFixerDadWithTheThermos_whenDrawn_thenItGlowsGoldBeyondItsOutline() {
        val items = listOf(HeroItem.THERMOS)
        val node = figure(HeroStyle.FIXER, items = items)
        val art = listOf("body", "arm.left", "hand", "held", "leftHandItem", "art")
        val pixels = capture { Figure(HeroStyle.FIXER, items = items) }
        val glow = pixels.at(node.at(art, GLOW_POINT))
        assertTrue("the glow covers the ground: $glow", glow != pixels[0, 0])
        assertTrue("the glow is gold: $glow", glow.red > glow.blue)
        // On the outline's ring, ink at 0.75 over the glow: darker than the glow beside it.
        val ring = pixels.at(node.at(art, OUTLINE_POINT))
        assertTrue(
            "the ring $ring is darker than the glow $glow",
            ring.red + ring.green + ring.blue < glow.red + glow.green + glow.blue - 1f,
        )
        assertColor(pixels, node.at(art + "body"), HeroInk.STEEL.pair, tolerance = GRADIENT_TOLERANCE)
    }

    @Test
    fun givenSmartDad_whenDrawn_thenHisGlassesRimIsInk() {
        val node = figure(HeroStyle.SMART)
        val pixels = capture { Figure(HeroStyle.SMART) }
        assertColor(pixels, node.at(listOf("body", "head", "glasses", "rim.left"), RIM_EDGE), HeroInk.INK.pair)
    }

    @Test
    fun givenSuperDad_whenTapped_thenHeCheersFor450msWithoutAnActionForTalkBack() {
        val hand = figure(HeroStyle.HERO, isCheering = true).at(listOf("body", "arm.right", "hand", "palm"))
        rule.mainClock.autoAdvance = false
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                HeroAvatar(
                    HeroStyle.HERO,
                    Modifier.testTag(TAG),
                    size = SIZE,
                    skin = AvatarSkin.MEDIUM_LIGHT,
                    contentDescription = DESCRIPTION,
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag(TAG).assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        val atRest = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        assertEquals("at rest, the hand isn't raised", atRest[0, 0], atRest.at(hand))

        rule.onNodeWithTag(TAG).performTouchInput { click() }
        // A frame for the tap to start the cheer, one to draw it.
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        assertColor(rule.onNodeWithTag(TAG).captureToImage().toPixelMap(), hand, AvatarSkin.MEDIUM_LIGHT.basePair)

        rule.mainClock.advanceTimeBy(CHEER_MILLIS)
        rule.mainClock.advanceTimeByFrame()
        val after = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        assertEquals("back at rest", after[0, 0], after.at(hand))
    }

    @Test
    fun givenADescription_whenTalkBackReadsTheAvatar_thenItIsOneImage() {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                HeroAvatar(HeroStyle.HERO, Modifier.testTag(TAG), contentDescription = DESCRIPTION)
            }
        }
        rule
            .onNodeWithTag(TAG)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(DESCRIPTION)))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image))
    }

    @Test
    fun givenNoDescription_whenTalkBackReads_thenTheAvatarIsNotThere() {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) { HeroAvatar(HeroStyle.HERO) }
        }
        rule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Role))
            .fetchSemanticsNodes()
            .let { assertTrue("no image node: $it", it.isEmpty()) }
    }

    @Test
    fun givenTwoSizes_whenDrawn_thenTheFrameKeepsTheAspectAndTheDrawingScales() {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                Column {
                    HeroAvatar(HeroStyle.HERO, Modifier.testTag(SMALL_TAG), size = SMALL)
                    HeroAvatar(HeroStyle.HERO, Modifier.testTag(TAG), size = SMALL * 2)
                }
            }
        }
        val small = drawnHeight(SMALL_TAG)
        val large = drawnHeight(TAG)
        assertEquals(2.0, large.toDouble() / small, SCALE_TOLERANCE)
    }

    /** The rows that differ from the window's ground, which the corner shows. */
    private fun drawnHeight(tag: String): Int {
        val bounds = rule.onNodeWithTag(tag).fetchSemanticsNode().size
        assertEquals(HeroAvatarDefaults.ASPECT_RATIO, bounds.width.toDouble() / bounds.height, ASPECT_TOLERANCE)
        val pixels = rule.onNodeWithTag(tag).captureToImage().toPixelMap()
        val ground = pixels[0, 0]
        val rows = (0 until pixels.height).filter { y -> (0 until pixels.width).any { x -> pixels[x, y] != ground } }
        return rows.last() - rows.first() + 1
    }

    @Test
    fun givenAnimationsOff_whenTheClockRuns_thenSuperDadWithLegendaryGearStandsStill() {
        val items = HeroItem.entries.filter { it.tier == HeroItem.Tier.LEGENDARY }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                HeroAvatar(HeroStyle.HERO, Modifier.testTag(TAG), size = SIZE, items = items)
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val first = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        rule.mainClock.advanceTimeBy(STILL_MILLIS)
        val later = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        assertTrue("the same pixels", first.buffer.contentEquals(later.buffer))
    }

    @Test
    fun givenAnOutlinedItem_whenTheThemeTurnsDark_thenItsKeptLayerIsDrawnAgainInTheDarkValue() {
        val items = listOf(HeroItem.THERMOS)
        val body =
            figure(HeroStyle.FIXER, items = items)
                .at(listOf("body", "arm.left", "hand", "held", "leftHandItem", "art", "body"))
        var dark by mutableStateOf(false)
        rule.setContent {
            DadSagaTheme(darkTheme = dark, increasedContrast = false) { Figure(HeroStyle.FIXER, items = items) }
        }
        assertColor(capture(), body, HeroInk.STEEL.pair, tolerance = GRADIENT_TOLERANCE)

        dark = true
        rule.waitForIdle()
        assertColor(capture(), body, HeroInk.STEEL.pair, dark = true, tolerance = GRADIENT_TOLERANCE)
    }

    private fun capture(): PixelMap = rule.onNodeWithTag(TAG).captureToImage().toPixelMap()

    private companion object {
        const val TAG = "hero"
        const val CHEER_MILLIS = 450L
        const val STILL_MILLIS = 1500L
        const val SMALL_TAG = "hero.small"
        const val DESCRIPTION = "Super Dad"
        val SIZE = 320.dp
        val SMALL = 100.dp
        const val GRADIENT_TOLERANCE = 40
        const val ASPECT_TOLERANCE = 0.02
        const val SCALE_TOLERANCE = 0.05

        /** Between the brows, in the head's frame. */
        const val FOREHEAD_Y = -33.0

        /** Above the quiff, in the figure's frame. */
        const val ABOVE_HEAD_Y = -75.0
        const val FACE_RADIUS = 20.0

        /** Inside the hair's dome, clear of the quiff, the sideburns and the brows, in the head's frame. */
        val HAIR_POINT = ArtVector(-10.0, -43.0)

        /** Left of the thermos (9 wide) and its 0.7 outline, inside its glow, in the item's frame. */
        val GLOW_POINT = ArtVector(-6.7, 1.0)

        /** Halfway across the thermos's 0.7 outline, left of its body, in the item's frame. */
        val OUTLINE_POINT = ArtVector(-4.85, 1.0)

        /** On the rim's stroke, 13 across, in the rim's frame. */
        val RIM_EDGE = ArtVector(-6.5, 0.0)
    }
}

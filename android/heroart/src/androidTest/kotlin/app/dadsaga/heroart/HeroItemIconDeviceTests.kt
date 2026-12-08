package app.dadsaga.heroart

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.heroart.art.ArtVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * The wardrobe's icons drawn (ADR-0108 §6): the stitching's dashes, a block's letter, a legendary item's glow, and the
 * square at every size. Run by hand on the emulator: `./gradlew :heroart:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class HeroItemIconDeviceTests {
    @get:Rule
    val rule = stillComposeRule()

    private var shown: Pair<HeroItem, Dp>? by mutableStateOf(null)

    /** The icon of [item] at [size]: the content is set once a test, then the icon changes in it. */
    private fun capture(
        item: HeroItem,
        size: Dp = SIZE,
    ): PixelMap {
        if (shown == null) {
            rule.setContent {
                DadSagaTheme(darkTheme = false, increasedContrast = false) {
                    shown?.let { (item, size) -> HeroItemIcon(item, Modifier.testTag(TAG), size = size) }
                }
            }
        }
        shown = item to size
        rule.waitForIdle()
        return rule.onNodeWithTag(TAG).captureToImage().toPixelMap()
    }

    /** The pixels along a line in the frame of the node at [path], every tenth of a unit. */
    private fun PixelMap.along(
        item: HeroItem,
        path: List<String>,
        from: ArtVector,
        to: ArtVector,
    ): List<Color> =
        (0..STEPS).map { step ->
            val f = step.toDouble() / STEPS
            val point = ArtVector(from.x + (to.x - from.x) * f, from.y + (to.y - from.y) * f)
            at(HeroItemArt.icon(item).at(path, HeroItemArt.CANVAS, point), HeroItemArt.CANVAS)
        }

    @Test
    fun givenTheBurpClothsIcon_whenDrawn_thenItsStitchingDashesAcrossTheClothsFace() {
        val pixels = capture(HeroItem.BURP_CLOTH)
        // Along the stitching's top side, the middle of its 0.5 border, clear of the corners.
        val line = pixels.along(HeroItem.BURP_CLOTH, PATH_STITCHING, ArtVector(-4.0, -3.05), ArtVector(4.0, -3.05))
        val stitched = line.count { near(it, HeroInk.CHEF_SHADE.pair) }
        val cloth = line.count { near(it, HeroInk.HIGHLIGHT.pair) }
        assertTrue("stitches: $stitched of ${line.size}", stitched > line.size / 4)
        assertTrue("gaps: $cloth of ${line.size}", cloth > line.size / 4)
    }

    @Test
    fun givenTheBlocksIcon_whenDrawn_thenTheALetterIsDrawnOnTheOrangeFace() {
        val pixels = capture(HeroItem.BLOCKS)
        val face = PATH_BLOCK_A + "face"
        val across =
            (-2..2).flatMap { row ->
                pixels.along(HeroItem.BLOCKS, face, ArtVector(-2.5, row * 0.6), ArtVector(2.5, row * 0.6))
            }
        assertTrue("the letter's pixels", across.any { near(it, HeroInk.HIGHLIGHT.pair) })
        assertTrue("the face's pixels", across.any { near(it, HeroInk.ORANGE.pair) })
    }

    @Test
    fun givenTheThermossIcon_whenDrawn_thenItGlowsGoldBeyondItsOutline() {
        val ground = capture(HeroItem.MUG)[0, 0]
        val pixels = capture(HeroItem.THERMOS)
        val glow =
            pixels.at(
                HeroItemArt.icon(HeroItem.THERMOS).at(listOf("art"), HeroItemArt.CANVAS, GLOW_POINT),
                HeroItemArt.CANVAS,
            )
        assertTrue("the glow $glow covers the ground $ground", glow != ground)
        assertTrue("the glow is gold: $glow", glow.red > glow.blue)
    }

    @Test
    fun givenEachSize_whenTheIconIsLaidOut_thenItIsSquareAndHasNoSemantics() {
        for (size in listOf(24.dp, 60.dp, 120.dp)) {
            val pixels = capture(HeroItem.MEGA_BAG, size)
            assertEquals("at $size", pixels.width, pixels.height)
            rule.onNodeWithTag(TAG).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        }
    }

    /** [pixel] is [pair]'s light colour, within a generous tolerance: the stitching's edges blend. */
    private fun near(
        pixel: Color,
        pair: ColorPair,
    ): Boolean {
        val rgb = pair.light
        val wanted =
            listOf(rgb shr RED_SHIFT, rgb shr GREEN_SHIFT, rgb).map { (it and CHANNEL) / CHANNEL.toFloat() }
        return listOf(pixel.red, pixel.green, pixel.blue).zip(wanted).all { (a, b) -> abs(a - b) <= NEAR }
    }

    private companion object {
        const val TAG = "item"
        val SIZE = 240.dp
        const val STEPS = 90
        const val NEAR = 0.12f
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8
        const val CHANNEL = 0xFF
        val PATH_STITCHING = listOf("art", "stitching")
        val PATH_BLOCK_A = listOf("art", "block.a")

        /** Left of the thermos's body (9 wide) and its 0.45 outline, inside its glow, in the art's frame. */
        val GLOW_POINT = ArtVector(-5.8, 1.0)
    }
}

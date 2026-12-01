package app.dadsaga.heroart

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtSize
import app.dadsaga.heroart.art.ArtTransform
import app.dadsaga.heroart.art.ArtVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlin.math.abs

// The pixel probes the avatars' device tests share (ADR-0093 §7, ADR-0094 §6): points the model gives, through the
// same ArtTransform the renderer draws with.

internal const val TOLERANCE = 8
private const val ALPHA_TOLERANCE = 0.02f
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val CHANNEL = 0xFF

/** The pixel at [point], in [canvas]'s design units from its top left. */
internal fun PixelMap.at(
    point: ArtVector,
    canvas: ArtSize,
) = this[(point.x * height / canvas.height).toInt(), (point.y * height / canvas.height).toInt()]

/** The pixel at [point] is [pair]'s colour in its appearance, opaque. */
@Suppress("LongParameterList") // The probe and what it expects.
internal fun assertColor(
    pixels: PixelMap,
    point: ArtVector,
    canvas: ArtSize,
    pair: ColorPair,
    dark: Boolean = false,
    tolerance: Int = TOLERANCE,
) {
    val pixel = pixels.at(point, canvas)
    val expected = if (dark) pair.dark else pair.light
    val channels =
        listOf(
            pixel.red to (expected shr RED_SHIFT),
            pixel.green to (expected shr GREEN_SHIFT),
            pixel.blue to expected,
        )
    for ((actual, rgb) in channels) {
        val wanted = rgb and CHANNEL
        assertTrue(
            "at $point: $pixel, not #${Integer.toHexString(expected)}",
            abs((actual * CHANNEL).toInt() - wanted) <= tolerance,
        )
    }
    assertEquals(1f, pixel.alpha, ALPHA_TOLERANCE)
}

/** Where [point], in the frame of the node at [path] below this one, sits on [canvas], from its top left. */
internal fun ArtNode.at(
    path: List<String>,
    canvas: ArtSize,
    point: ArtVector = ArtVector.ZERO,
): ArtVector {
    val chain = path.runningFold(this) { node, part -> node.children.single { it.part == part } }
    val placed = chain.foldRight(point) { node, inner -> ArtTransform.of(node).apply(inner) }
    return ArtVector(placed.x + canvas.width / 2, placed.y + canvas.height / 2)
}

/** The system's animations off, as "Remove animations" sets them (ADR-0095 §1). */
private object AnimationsOff : MotionDurationScale {
    override val scaleFactor = 0f
}

/** A rule whose effects see the animations off: the avatars stand still, cheer at once and don't grow in. */
internal fun stillComposeRule(): ComposeContentTestRule =
    createComposeRule(ComposeUiTestConfig(effectContext = AnimationsOff))

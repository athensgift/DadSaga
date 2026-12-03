package app.dadsaga.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration

/**
 * Sparkles that fly out from the centre once and fade, behind a celebration's badge (iOS's `CelebrationBurst`,
 * ADR-0100 §6): a ring and [sparkles] four-pointed [Sparkle]s, near and far by turns, eased out over 0.9 s after
 * [delay]. It plays once for as long as it stays composed, so a caller keys it by the moment it celebrates.
 *
 * With the system's animations off it draws nothing, as iOS's under Reduce Motion: the badge alone says it. It has no
 * semantics and takes no touches. Its own size is the ring's widest; the sparkles draw past it, unclipped.
 *
 * @param color the sparkles' colour, e.g. the boss tint for a boss.
 * @param radius how far the far sparkles fly from the centre.
 * @param delay how long to wait first, e.g. for a sheet to finish closing over it.
 */
@Composable
fun CelebrationBurst(
    color: Color,
    modifier: Modifier = Modifier,
    sparkles: Int = DEFAULT_SPARKLES,
    radius: Dp = DEFAULT_RADIUS.dp,
    delay: Duration = Duration.ZERO,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(progress) {
        // Read in the effect, where Compose puts the system's scale (ADR-0095 §1); at 0 the burst never starts.
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        delay(delay)
        progress.animateTo(1f, tween(DURATION_MILLIS, easing = EaseOut))
    }
    Spacer(
        modifier.size(radius * 2).drawBehind {
            drawBurst(BurstFrame(progress.value.toDouble()), color, sparkles, radius.toPx())
        },
    )
}

/**
 * One frame of the burst at [progress], from 0 to 1: plain arithmetic, so the JVM tests read it.
 */
internal class BurstFrame(
    val progress: Double,
) {
    /** Fades in over the first tenth, holds, then fades out over the last 40 %. */
    val visibility: Double
        get() =
            if (progress <
                FADE_OUT_FROM
            ) {
                minOf(progress * FADE_IN_RATE, 1.0)
            } else {
                (1 - progress) / (1 - FADE_OUT_FROM)
            }

    /** Each sparkle's scale: small, largest near 0.4, smaller again as it fades. */
    val sparkleScale: Double
        get() = SCALE_BASE + SCALE_RANGE * (1 - abs(progress - SCALE_PEAK))

    /** How far the sparkles have turned, in degrees. */
    val turn: Double
        get() = QUARTER_TURN * progress

    /** The [index]th sparkle's reach, as a share of the radius: near and far by turns, so it isn't a perfect ring. */
    fun reach(index: Int): Double = (if (index % 2 == 0) 1.0 else NEAR_REACH) * progress

    /** The [index]th sparkle's side in dp before its scale. */
    fun side(index: Int): Double = if (index % 2 == 0) FAR_SIDE else NEAR_SIDE

    companion object {
        private const val FADE_OUT_FROM = 0.6
        private const val FADE_IN_RATE = 10
        private const val SCALE_BASE = 0.4
        private const val SCALE_RANGE = 0.8
        private const val SCALE_PEAK = 0.4
        private const val QUARTER_TURN = 90.0
        private const val NEAR_REACH = 0.72
        private const val FAR_SIDE = 14.0
        private const val NEAR_SIDE = 9.0
    }
}

private fun DrawScope.drawBurst(
    frame: BurstFrame,
    color: Color,
    sparkles: Int,
    radius: Float,
) {
    val alpha = frame.visibility.toFloat().coerceIn(0f, 1f)
    if (alpha == 0f) return
    drawCircle(
        color.copy(alpha = RING_OPACITY * alpha),
        radius = radius * frame.progress.toFloat(),
        style = Stroke(RING_WIDTH.dp.toPx()),
    )
    // The far and the near sparkle's outlines, made once per frame.
    val paths = listOf(0, 1).map { sparklePath(frame.side(it).dp.toPx()) }
    repeat(sparkles) { index ->
        val angle = index.toDouble() / sparkles * 2 * PI
        val reach = radius * frame.reach(index)
        val at = Offset(center.x + (cos(angle) * reach).toFloat(), center.y + (sin(angle) * reach).toFloat())
        val path = paths[index % 2]
        translate(at.x, at.y) {
            scale(frame.sparkleScale.toFloat(), pivot = Offset.Zero) {
                rotate(frame.turn.toFloat(), pivot = Offset.Zero) {
                    drawPath(path, color.copy(alpha = alpha))
                }
            }
        }
    }
}

/** A sparkle [side] wide, centred on the origin. */
private fun sparklePath(side: Float) =
    Sparkle.elements(ShapeRect(-side / 2.0, -side / 2.0, side.toDouble(), side.toDouble())).toComposePath()

private const val DEFAULT_SPARKLES = 12
private const val DEFAULT_RADIUS = 120
private const val DURATION_MILLIS = 900
private const val RING_OPACITY = 0.5f
private const val RING_WIDTH = 3

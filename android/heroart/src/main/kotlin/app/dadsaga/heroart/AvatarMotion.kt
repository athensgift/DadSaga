package app.dadsaga.heroart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import app.dadsaga.heroart.art.ArtLerp
import app.dadsaga.heroart.art.ArtNode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.time.Duration

// How the avatars move (ADR-0095): the idle on Compose's frame clock, the cheer's spring, the growing in, all still
// when the system's animations are off.

/** iOS's springs in Compose's terms: stiffness (2π / response)², `dampingFraction` as the ratio, at unit mass. */
internal object AvatarSprings {
    /** Below this a spring's progress counts as settled. */
    const val VISIBILITY = 0.001f

    fun stiffness(response: Double): Float {
        val omega = 2 * PI / response
        return (omega * omega).toFloat()
    }

    /** `.spring(response: 0.3, dampingFraction: 0.45)`. */
    val CHEER: SpringSpec<Float> =
        spring(dampingRatio = 0.45f, stiffness = stiffness(0.3), visibilityThreshold = VISIBILITY)

    /** `.spring(response: 0.5, dampingFraction: 0.6)`. */
    val GROW: SpringSpec<Float> =
        spring(dampingRatio = 0.6f, stiffness = stiffness(0.5), visibilityThreshold = VISIBILITY)
}

/** A child idles this far ahead of the dad, as iOS's `time + 0.7`. */
internal const val CHILD_LEAD_SECONDS = 0.7

/**
 * Animations are off when the effect context's [MotionDurationScale] is 0 (ADR-0095 §1): Compose sets it from the
 * system's animator scale, which "Remove animations" turns to 0. Read only in effects: in composition it can throw.
 */
private suspend fun animationsAreOff(): Boolean = coroutineContext[MotionDurationScale]?.scaleFactor == 0f

/**
 * The idle's clock: the frame time less what it was held for (ADR-0117), the same for every avatar drawn in one frame,
 * so they move in step as on iOS. `null` while still. Read only in the draw phase, so the idle redraws a canvas without
 * recomposing it.
 *
 * @param isHeld whether the idle holds its pose now; snapshot state, read in the clock's effect.
 */
@Stable
internal class IdleClock(
    val isHeld: () -> Boolean = { false },
) {
    var seconds: Double? by mutableStateOf(null)
        private set

    private var lastFrame: Long? = null
    private var heldAt: Long? = null
    private var heldNanos = 0L

    /** A frame at [nanos]. The first one after a hold shows the held pose. Avatars sharing the clock tick it alike. */
    fun tick(nanos: Long) {
        heldAt?.let { heldNanos += nanos - it }
        heldAt = null
        lastFrame = nanos
        seconds = (nanos - heldNanos) / NANOS_PER_SECOND
    }

    /** Keeps the last frame's pose until the next [tick]. */
    fun hold() {
        heldAt = heldAt ?: lastFrame
    }

    /** The pose at rest, with animations off. */
    fun rest() {
        seconds = null
    }

    fun pose(lead: Double): HeroPose = seconds?.let { HeroPose.at(it + lead) } ?: HeroPose.REST
}

/** The clock [HoldingAvatars] shares; without one, each avatar has its own, on the bare frame time. */
private val LocalIdleClock = staticCompositionLocalOf<IdleClock?> { null }

/**
 * The avatars in [content] hold their pose while [isHeld], and go on from it afterwards (ADR-0117). They share one
 * clock, kept here, so they stay in step and one that leaves and returns during a hold has the same pose. A cheer and
 * the growing in still play.
 *
 * @param isHeld read in an effect, never in composition; it reads snapshot state, as a list's `isScrollInProgress`.
 */
@Composable
fun HoldingAvatars(
    isHeld: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val held by rememberUpdatedState(isHeld)
    val clock = remember { IdleClock { held() } }
    CompositionLocalProvider(LocalIdleClock provides clock, content = content)
}

/** The shared clock or the avatar's own, run by each avatar on screen: with none there, no frame is asked for. */
@Composable
internal fun rememberIdleClock(): IdleClock {
    val clock = LocalIdleClock.current ?: remember { IdleClock() }
    LaunchedEffect(clock) {
        val motion = coroutineContext[MotionDurationScale]
        snapshotFlow { (motion?.scaleFactor == 0f) to clock.isHeld() }.collectLatest { (off, held) ->
            when {
                off -> {
                    clock.rest()
                }

                held -> {
                    // A clock with no pose yet, as home's when the family first appears during a scroll, takes one.
                    if (clock.seconds == null) withInfiniteAnimationFrameNanos(clock::tick)
                    clock.hold()
                }

                // Infinite, so a test whose clock auto-advances cancels it, and the avatars stay at rest there.
                else -> {
                    while (true) withInfiniteAnimationFrameNanos(clock::tick)
                }
            }
        }
    }
    return clock
}

private const val NANOS_PER_SECOND = 1e9

/** The growing in: [progress] springs from 0 to 1 the first time the avatar appears, and never again. */
@Stable
internal class GrowIn(
    hasGrown: Boolean,
) {
    val progress = Animatable(if (hasGrown) 1f else 0f, visibilityThreshold = AvatarSprings.VISIBILITY)
}

@Composable
internal fun rememberGrowIn(after: Duration): GrowIn {
    // Saved, so a fold, a rotation or a return to the screen doesn't grow it again: iOS's view keeps its state.
    var hasGrown by rememberSaveable { mutableStateOf(false) }
    val grow = remember { GrowIn(hasGrown) }
    LaunchedEffect(grow) {
        if (grow.progress.value < 1f) {
            hasGrown = true
            if (animationsAreOff()) {
                grow.progress.snapTo(1f)
            } else {
                delay(after)
                grow.progress.animateTo(1f, AvatarSprings.GROW)
            }
        }
    }
    return grow
}

/** Scale 0.6 → 1 and opacity 0 → 1 about [origin], read in the layer phase; each part fades, as SwiftUI's opacity. */
internal fun Modifier.grownIn(
    grow: GrowIn,
    origin: TransformOrigin,
): Modifier =
    graphicsLayer {
        val g = grow.progress.value
        val scale = GROW_FROM + (1 - GROW_FROM) * g
        scaleX = scale
        scaleY = scale
        alpha = g.coerceIn(0f, 1f)
        transformOrigin = origin
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

private const val GROW_FROM = 0.6f

/** One avatar's motion: its clock, its cheer and its growing in. */
@Stable
internal class AvatarMotion(
    val clock: IdleClock,
    val cheer: CheerState,
    val grow: GrowIn,
)

@Composable
internal fun rememberAvatarMotion(
    cheerTrigger: Int,
    growDelay: Duration,
    onCheer: (byTap: Boolean) -> Unit = {},
): AvatarMotion {
    val clock = rememberIdleClock()
    val cheer = rememberCheer(cheerTrigger, onCheer)
    val grow = rememberGrowIn(growDelay)
    return remember(clock, cheer, grow) { AvatarMotion(clock, cheer, grow) }
}

/**
 * The frame's description for [pose] at the cheer's progress [cheer] (ADR-0095 §3): the resting one at 0, the
 * cheering one at 1, the two blended between and beyond.
 */
internal fun avatarFrame(
    pose: HeroPose,
    cheer: Float,
    build: (pose: HeroPose, isCheering: Boolean) -> ArtNode,
): ArtNode =
    when (cheer) {
        0f -> build(pose, false)
        1f -> build(pose, true)
        else -> ArtLerp.between(build(pose, false), build(pose, true), cheer.toDouble())
    }

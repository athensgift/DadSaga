package app.dadsaga.heroart

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * When an avatar cheers, as iOS's `cheer()` decides it (ADR-0094 §4): raising the trigger starts a cheer, lowering it
 * does nothing, and a cheer asked for while one shows is ignored. The trigger's first value starts none. Pure, so the
 * JVM tests it; [CheerState] runs it on Compose's clock.
 */
internal class CheerRule(
    initialTrigger: Int,
) {
    private var lastTrigger = initialTrigger

    var isCheering = false
        private set

    /** The trigger moved to [trigger]; true when that starts a cheer. */
    fun triggered(trigger: Int): Boolean {
        val raised = trigger > lastTrigger
        lastTrigger = trigger
        return raised && start()
    }

    /** The avatar was tapped; true when that starts a cheer. */
    fun tapped(): Boolean = start()

    fun ended() {
        isCheering = false
    }

    private fun start(): Boolean {
        if (isCheering) return false
        isCheering = true
        return true
    }

    companion object {
        /** How long a cheer shows, before it springs back: iOS's. */
        val DURATION = 450.milliseconds
    }
}

/**
 * The cheer's state for one avatar: [progress] springs to 1 when a cheer starts and back to 0 after
 * [CheerRule.DURATION], from where it is and with its velocity, as SwiftUI's successor spring (ADR-0095 §3). With the
 * system's animations off the spring ends on its next frame: the cheering figure at once, for 450 ms.
 *
 * @param onTap runs once for each cheer a tap starts, never for one asked for while one shows: the dad's haptic. A
 *   raised trigger runs nothing: home plays that cheer's haptic itself, hero on screen or not (ADR-0100 §7).
 */
@Stable
internal class CheerState(
    initialTrigger: Int,
    private val scope: CoroutineScope,
    private val onTap: () -> Unit = {},
) {
    private val rule = CheerRule(initialTrigger)

    /** 0 at rest, 1 cheering; past either while the spring overshoots. */
    val progress = Animatable(0f, visibilityThreshold = AvatarSprings.VISIBILITY)

    fun triggered(trigger: Int) = show(rule.triggered(trigger))

    fun tapped() {
        if (rule.tapped()) {
            onTap()
            show(true)
        }
    }

    private fun show(starts: Boolean) {
        if (!starts) return
        scope.launch {
            launch { progress.animateTo(1f, AvatarSprings.CHEER) }
            try {
                delay(CheerRule.DURATION)
            } finally {
                rule.ended()
                // A cancelled scope (the avatar left) launches nothing.
                scope.launch { progress.animateTo(0f, AvatarSprings.CHEER) }
            }
        }
    }
}

/** A [CheerState] that follows [trigger], running [onTap] as each tapped cheer starts. */
@Composable
internal fun rememberCheer(
    trigger: Int,
    onTap: () -> Unit = {},
): CheerState {
    val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onTap)
    val cheer = remember(scope) { CheerState(trigger, scope) { tap() } }
    LaunchedEffect(cheer, trigger) { cheer.triggered(trigger) }
    return cheer
}

package app.dadsaga.heroart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
        /** How long a cheer shows: iOS's, under Reduce Motion. */
        val DURATION = 450.milliseconds
    }
}

/** The cheer's state for one avatar: shows for [CheerRule.DURATION], then the avatar is back at rest. */
@Stable
internal class CheerState(
    initialTrigger: Int,
    private val scope: CoroutineScope,
) {
    private val rule = CheerRule(initialTrigger)

    var isCheering by mutableStateOf(false)
        private set

    fun triggered(trigger: Int) = show(rule.triggered(trigger))

    fun tapped() = show(rule.tapped())

    private fun show(starts: Boolean) {
        if (!starts) return
        isCheering = true
        scope.launch {
            try {
                delay(CheerRule.DURATION)
            } finally {
                rule.ended()
                isCheering = false
            }
        }
    }
}

/** A [CheerState] that follows [trigger]. */
@Composable
internal fun rememberCheer(trigger: Int): CheerState {
    val scope = rememberCoroutineScope()
    val cheer = remember(scope) { CheerState(trigger, scope) }
    LaunchedEffect(cheer, trigger) { cheer.triggered(trigger) }
    return cheer
}

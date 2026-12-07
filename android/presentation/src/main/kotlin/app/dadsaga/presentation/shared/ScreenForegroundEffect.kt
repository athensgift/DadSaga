package app.dadsaga.presentation.shared

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * A tab's screen started and stopped with the app (ADR-0106 §2): [onStarted] at each start, [onStopped] at a stop for
 * the background or for a recreation (`forRecreation`, a turned phone), which a view model reads nothing after. A
 * dispose while started is a switch of tab, which the root's `shows` already tells the view model of.
 */
@Composable
fun ScreenForegroundEffect(
    key: Any,
    onStarted: () -> Unit,
    onStopped: (forRecreation: Boolean) -> Unit,
) {
    val activity = LocalActivity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LifecycleStartEffect(key) {
        onStarted()
        onStopOrDispose {
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                onStopped(activity?.isChangingConfigurations == true)
            }
        }
    }
}

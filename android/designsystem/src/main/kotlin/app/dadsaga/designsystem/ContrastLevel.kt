package app.dadsaga.designsystem

import android.app.UiModeManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** `UiModeManager.getContrast()` is in [-1, 1], 0 the default: above it, the contrast is raised (ADR-0086 §5). */
internal fun isIncreased(contrast: Float): Boolean = contrast > 0f

/**
 * Whether the system's contrast is raised, followed while composed. API 34 has the setting; API 33 has none, so the
 * standard values draw there.
 */
@Composable
fun isIncreasedContrast(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
    val context = LocalContext.current
    val uiMode = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var increased by remember(uiMode) { mutableStateOf(isIncreased(uiMode.contrast)) }
    DisposableEffect(uiMode) {
        val listener = UiModeManager.ContrastChangeListener { increased = isIncreased(it) }
        uiMode.addContrastChangeListener(context.mainExecutor, listener)
        increased = isIncreased(uiMode.contrast)
        onDispose { uiMode.removeContrastChangeListener(listener) }
    }
    return increased
}

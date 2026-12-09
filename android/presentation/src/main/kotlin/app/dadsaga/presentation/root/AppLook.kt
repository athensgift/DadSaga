package app.dadsaga.presentation.root

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.designsystem.LocalHapticsEnabled
import app.dadsaga.presentation.shared.AppearanceChoice
import app.dadsaga.presentation.shared.PreferencesChoice

/**
 * The dad's look and haptics, applied where the app draws (ADR-0109 §4), iOS's `View+WindowAppearance`: the theme
 * light or dark as he chose, or as the phone is, and the haptics switch for every composition under it, dialogs and
 * sheets included. A change shows at once, with no recreation.
 *
 * What the theme can't reach follows too: the system bars' icons suit the app's look, and the window's own ground is
 * the app's, so a recreation (a language change, a rotation) never shows the phone's other look for a frame. Other
 * apps' windows, the keyboard and the pickers, follow the phone.
 */
@Composable
fun AppLook(
    preferences: PreferencesChoice,
    content: @Composable () -> Unit,
) {
    val dark =
        when (preferences.appearance) {
            AppearanceChoice.SYSTEM -> isSystemInDarkTheme()
            AppearanceChoice.LIGHT -> false
            AppearanceChoice.DARK -> true
        }
    DadSagaTheme(darkTheme = dark) {
        val ground = DSColor.background.toArgb()
        val activity = LocalActivity.current as? ComponentActivity
        DisposableEffect(activity, dark, ground) {
            activity?.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
            )
            activity?.window?.setBackgroundDrawable(ColorDrawable(ground))
            onDispose {}
        }
        CompositionLocalProvider(LocalHapticsEnabled provides preferences.isHapticsEnabled, content = content)
    }
}

/** `enableEdgeToEdge`'s own scrims for a three-button bar, which it doesn't make public. */
private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

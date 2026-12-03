package app.dadsaga.designsystem

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether cheers and celebrations play a haptic: iOS's `isHapticsEnabled` (ADR-0030 §4, ADR-0100 §7). The root provides
 * it from the dad's preferences with their switch (2.9b); until then it is its default, on, the preference's default.
 * Each haptic goes through Compose's `LocalHapticFeedback`, the platform's view haptic, which needs no permission and
 * honours the phone's own touch feedback setting.
 */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

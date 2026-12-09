package app.dadsaga.presentation.shared

import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Preferences

/** The look the dad chose: iOS's `AppearanceChoice` (ADR-0030 §3, ADR-0109 §3). */
enum class AppearanceChoice {
    /** Follows the phone's light or dark look. */
    SYSTEM,
    LIGHT,
    DARK,
}

/**
 * The dad's preferences as the screens show them (ADR-0109 §3): no Domain type in a view state (ADR-0097 §3). The root
 * holds them, so every screen draws with them at once.
 */
data class PreferencesChoice(
    val appearance: AppearanceChoice = AppearanceChoice.SYSTEM,
    val isHapticsEnabled: Boolean = true,
) {
    fun toDomain(): Preferences =
        Preferences(
            appearance =
                when (appearance) {
                    AppearanceChoice.SYSTEM -> Appearance.SYSTEM
                    AppearanceChoice.LIGHT -> Appearance.LIGHT
                    AppearanceChoice.DARK -> Appearance.DARK
                },
            hapticsEnabled = isHapticsEnabled,
        )

    companion object {
        fun of(preferences: Preferences): PreferencesChoice =
            PreferencesChoice(
                appearance =
                    when (preferences.appearance) {
                        Appearance.SYSTEM -> AppearanceChoice.SYSTEM
                        Appearance.LIGHT -> AppearanceChoice.LIGHT
                        Appearance.DARK -> AppearanceChoice.DARK
                    },
                isHapticsEnabled = preferences.hapticsEnabled,
            )
    }
}

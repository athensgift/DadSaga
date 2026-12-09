package app.dadsaga.presentation.root

import app.dadsaga.localization.LocalizedText

/** The four tabs, in iOS's order (ADR-0061, ADR-0096 §5). */
enum class RootTab {
    ADVENTURE,
    MAP,
    TIMELINE,
    SETTINGS,
}

/** A tab with its title, which names it in the bar or the rail and for TalkBack. */
data class RootTabItem(
    val tab: RootTab,
    val title: LocalizedText,
)

/** What the root shows (ADR-0096 §3): iOS's `loading`, `onboarding`, `home` and `unavailable`. */
sealed interface RootViewState {
    /** The profile is being read: the ground only, under the system's splash on a cold start. */
    data object Loading : RootViewState

    /** No profile yet: onboarding, which hands back through `RootViewModel.onboardingFinished()` (ADR-0097 §5). */
    data object Onboarding : RootViewState

    /**
     * The four tabs, one of them selected (ADR-0109 §9).
     *
     * @property generation counts the sagas imported: a new one builds every tab and its saved state anew.
     * @property tabsHeld a copy is being made, saved or imported: no other tab can be chosen until it ends.
     */
    data class Home(
        val tabs: List<RootTabItem>,
        val selectedTab: RootTab,
        val generation: Int = 0,
        val tabsHeld: Boolean = false,
    ) : RootViewState

    /** The calm screen: the store didn't open, and nothing was deleted or recreated (ADR-0026, ADR-0088 §4). */
    data class Unavailable(
        val title: LocalizedText,
        val message: LocalizedText,
        val retry: LocalizedText,
    ) : RootViewState
}

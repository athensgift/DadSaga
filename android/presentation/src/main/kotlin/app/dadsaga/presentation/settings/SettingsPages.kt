package app.dadsaga.presentation.settings

import app.dadsaga.presentation.family.FamilyViewModel
import app.dadsaga.presentation.hero.HeroSettingsViewModel
import app.dadsaga.presentation.wardrobe.WardrobeViewModel
import kotlinx.coroutines.CoroutineScope

/**
 * Builds the pages pushed from Settings, iOS's `SettingsPages` (ADR-0108 §4): each page's view model is built once,
 * when its row is tapped, in Settings' scope. A plain class of three factories, so a test builds fakes.
 *
 * @param makeFamily takes `onClose`, which closes the page: Settings' `closePage`.
 */
class SettingsPages(
    val makeHero: (CoroutineScope) -> HeroSettingsViewModel,
    val makeWardrobe: (CoroutineScope) -> WardrobeViewModel,
    val makeFamily: (scope: CoroutineScope, onClose: () -> Unit) -> FamilyViewModel,
)

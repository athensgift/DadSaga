package app.dadsaga.presentation.settings

import app.dadsaga.presentation.datatransfer.DataExportViewModel
import app.dadsaga.presentation.family.FamilyViewModel
import app.dadsaga.presentation.hero.HeroSettingsViewModel
import app.dadsaga.presentation.reminder.ReminderSettingsViewModel
import app.dadsaga.presentation.wardrobe.WardrobeViewModel
import kotlinx.coroutines.CoroutineScope

/**
 * Builds the pages pushed from Settings, iOS's `SettingsPages` (ADR-0108 §4): each page's view model is built once,
 * when its row is tapped, in Settings' scope. A plain class of factories, so a test builds fakes.
 *
 * @param makeFamily takes `onClose`, which closes the page: Settings' `closePage`.
 * @param makeDataExport takes the root's `setTabsHeld` and `sagaImported` (ADR-0109 §8, §9).
 */
class SettingsPages(
    val makeHero: (CoroutineScope) -> HeroSettingsViewModel,
    val makeWardrobe: (CoroutineScope) -> WardrobeViewModel,
    val makeFamily: (scope: CoroutineScope, onClose: () -> Unit) -> FamilyViewModel,
    val makeDataExport: (
        scope: CoroutineScope,
        onWorking: (Boolean) -> Unit,
        onImported: () -> Unit,
    ) -> DataExportViewModel,
    val makeReminder: (CoroutineScope) -> ReminderSettingsViewModel,
)

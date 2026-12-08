package app.dadsaga.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.presentation.family.FamilyViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The Settings tab (ADR-0108 §4): the list of "Hero & family", and the page open over it. A page's view model is made
 * through [pages] when its row is tapped, in this view model's scope, so a save the page started finishes after it
 * closes. It imports neither Compose nor `android.*`, so its tests run on the JVM. Its actions run on the main thread.
 *
 * @param shown whether Settings is the tab shown, from the root (`RootViewModel.shows`): `true` tells the open page,
 *   as iOS's `.task` runs again when the tab appears. A recreation of the Activity emits nothing new.
 * @param scope where the pages run, cancelled when the view model is cleared.
 */
class SettingsViewModel(
    private val pages: SettingsPages,
    shown: Flow<Boolean>,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope),
    SettingsActions {
    private val mutableState = MutableStateFlow(SettingsViewState())
    val state: StateFlow<SettingsViewState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            shown.distinctUntilChanged().collect { isShown ->
                if (isShown) (mutableState.value.page as? SettingsPage.Wardrobe)?.model?.settingsShown()
            }
        }
    }

    override fun open(row: SettingsRow) {
        if (mutableState.value.page != null) return
        val page =
            when (row) {
                SettingsRow.HERO -> SettingsPage.Hero(pages.makeHero(viewModelScope))
                SettingsRow.WARDROBE -> SettingsPage.Wardrobe(pages.makeWardrobe(viewModelScope))
                SettingsRow.FAMILY -> SettingsPage.Family(family())
            }
        mutableState.value = SettingsViewState(page)
    }

    /** My family closes itself, and only itself: a late close from a page already gone closes no other. */
    private fun family(): FamilyViewModel {
        var made: FamilyViewModel? = null
        made =
            pages.makeFamily(viewModelScope) {
                if ((mutableState.value.page as? SettingsPage.Family)?.model === made) closePage()
            }
        return made
    }

    override fun closePage() {
        mutableState.update { it.copy(page = null) }
    }
}

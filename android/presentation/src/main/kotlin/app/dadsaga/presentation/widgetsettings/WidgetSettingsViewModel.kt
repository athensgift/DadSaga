package app.dadsaga.presentation.widgetsettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.GetProfileUseCase
import app.dadsaga.localization.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Presenter for one widget's page: which child it shows, and whether the moment's photo appears (ADR-0023, ADR-0114
 * §6), iOS's `SelectChildIntent`, whose page the system draws there. Its actions run on the main thread.
 *
 * @param storedChildID the child stored for the widget; `null`, or one no longer in the family, shows the first.
 * @param store keeps the choice for this widget and draws it again. A save that has started finishes, even if the page
 * closes.
 */
class WidgetSettingsViewModel(
    private val getProfile: GetProfileUseCase,
    private val storedChildID: UUID?,
    private val storedShowsPhoto: Boolean,
    private val store: suspend (childID: UUID?, showsPhoto: Boolean) -> Unit,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope),
    WidgetSettingsActions {
    private val mutableState = MutableStateFlow<WidgetSettingsViewState>(WidgetSettingsViewState.Loading)
    val state: StateFlow<WidgetSettingsViewState> = mutableState.asStateFlow()

    /**
     * A choice the dad made here. Without one the stored id is kept as it is: a child removed from the family may come
     * back, and changing only the photo doesn't settle on another.
     */
    private var chosenID: UUID? = null

    init {
        viewModelScope.launch { load() }
    }

    override fun selectChild(id: UUID) =
        change {
            chosenID = id
            copy(selectedID = id, error = null)
        }

    override fun setShowsPhoto(showsPhoto: Boolean) = change { copy(showsPhoto = showsPhoto, error = null) }

    // A broad catch: whatever the save throws, the dad reads "Couldn't save". Nothing is logged.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun save() {
        val shown = (mutableState.value as? WidgetSettingsViewState.Loaded)?.copy(error = null) ?: return
        if (shown.isSaving || shown.isSaved) return
        mutableState.value = shown.copy(isSaving = true)
        viewModelScope.launch {
            val saved =
                try {
                    withContext(NonCancellable) { store(chosenID ?: storedChildID, shown.showsPhoto) }
                    shown.copy(isSaved = true)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    shown.copy(error = Strings.saveFailed)
                }
            mutableState.value = saved
        }
    }

    // A broad catch, as the widget's own read: the store that can't be read is the widget's line.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun load() {
        val children =
            try {
                getProfile.execute()?.children.orEmpty()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                emptyList()
            }
        val selected = children.firstOrNull { it.id == storedChildID } ?: children.firstOrNull()
        mutableState.value =
            if (selected == null) {
                WidgetSettingsViewState.Unavailable(Strings.openDadsagaToStartThe)
            } else {
                WidgetSettingsViewState.Loaded(
                    children = children.map { WidgetChildRow(it.id, it.name) },
                    selectedID = selected.id,
                    showsPhoto = storedShowsPhoto,
                )
            }
    }

    private fun change(edit: WidgetSettingsViewState.Loaded.() -> WidgetSettingsViewState.Loaded) {
        val shown = mutableState.value as? WidgetSettingsViewState.Loaded ?: return
        if (!shown.isSaving && !shown.isSaved) mutableState.value = shown.edit()
    }
}

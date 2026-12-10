package app.dadsaga.presentation.widgetsettings

import app.dadsaga.localization.LocalizedText
import java.util.UUID

/** The widget's page (ADR-0114 §6): reading, nothing to choose yet, or the choice. */
sealed interface WidgetSettingsViewState {
    data object Loading : WidgetSettingsViewState

    /** No family yet, or the saga can't be read: the widget's own line, and no Save. */
    data class Unavailable(
        val message: LocalizedText,
    ) : WidgetSettingsViewState

    /**
     * @property error the save failed; the page stays with what the dad chose.
     * @property isSaved the page is done and closes.
     */
    data class Loaded(
        val children: List<WidgetChildRow>,
        val selectedID: UUID,
        val showsPhoto: Boolean,
        val isSaving: Boolean = false,
        val error: LocalizedText? = null,
        val isSaved: Boolean = false,
    ) : WidgetSettingsViewState
}

/** A child the widget can show. */
data class WidgetChildRow(
    val id: UUID,
    val name: String,
)

/** What the page does; nothing is stored before [save]. */
interface WidgetSettingsActions {
    fun selectChild(id: UUID)

    fun setShowsPhoto(showsPhoto: Boolean)

    fun save()
}

package app.dadsaga.widget

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.domain.uuidOrNull
import app.dadsaga.domain.uuidString
import java.util.UUID

/**
 * What the dad chose for one widget (ADR-0023, ADR-0114 §6), iOS's `SelectChildIntent`. Kept in the widget's own Glance
 * state, which Glance deletes with the widget. It holds no name.
 *
 * @property childID `null` is the first child, as is one no longer in the family; the id stays, so a child who comes
 * back shows again.
 */
data class WidgetChoice(
    val childID: UUID? = null,
    val showsPhoto: Boolean = true,
) {
    fun writeTo(state: MutablePreferences) {
        if (childID == null) state.remove(CHILD) else state[CHILD] = childID.uuidString
        state[SHOWS_PHOTO] = showsPhoto
    }

    companion object {
        private val CHILD = stringPreferencesKey("child")
        private val SHOWS_PHOTO = booleanPreferencesKey("showsPhoto")

        /** A widget never configured has neither key: the first child, the photo on. */
        fun of(state: Preferences): WidgetChoice =
            WidgetChoice(childID = state[CHILD]?.let(::uuidOrNull), showsPhoto = state[SHOWS_PHOTO] ?: true)
    }
}

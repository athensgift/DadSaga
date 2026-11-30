package app.dadsaga.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.application.PreferencesRepository
import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException
import androidx.datastore.preferences.core.Preferences as StoredPreferences

/**
 * The dad's preferences in Preferences DataStore, in the app's private files (ADR-0030 §3, ADR-0089 §7). One key per
 * field, so a field added later never resets the others; anything missing, unknown, of another type or damaged reads as
 * the default. Build one per process: two DataStores on one file break both.
 */
class DataStorePreferencesRepository internal constructor(
    private val store: DataStore<StoredPreferences>,
) : PreferencesRepository {
    override suspend fun fetch(): Preferences {
        val stored =
            try {
                store.data.first().asMap()
            } catch (_: IOException) {
                return Preferences.DEFAULT
            }
        // Read through the map and `as?`, never `stored[key]`: a typed get casts unchecked, so a value of another type
        // would throw at its use (Swift's `as? Bool`). Keys compare by name.
        val appearance =
            when (stored[stringPreferencesKey(APPEARANCE)] as? String) {
                "light" -> Appearance.LIGHT
                "dark" -> Appearance.DARK
                else -> Appearance.SYSTEM
            }
        val haptics = stored[booleanPreferencesKey(HAPTICS)] as? Boolean ?: Preferences.DEFAULT.hapticsEnabled
        return Preferences(appearance = appearance, hapticsEnabled = haptics)
    }

    /** A save that fails is dropped, and the screen keeps the value it shows (ADR-0030 §3). */
    override suspend fun save(preferences: Preferences) {
        try {
            store.edit {
                it[stringPreferencesKey(APPEARANCE)] = raw(preferences.appearance)
                it[booleanPreferencesKey(HAPTICS)] = preferences.hapticsEnabled
            }
        } catch (_: IOException) {
            // Dropped, as the port says.
        }
    }

    private fun raw(appearance: Appearance): String =
        when (appearance) {
            Appearance.SYSTEM -> "system"
            Appearance.LIGHT -> "light"
            Appearance.DARK -> "dark"
        }

    companion object {
        /** Swift's keys (`UserDefaultsPreferencesRepository`). */
        internal const val APPEARANCE = "preferences.appearance"
        internal const val HAPTICS = "preferences.haptics"
        const val FILE_NAME = "preferences.preferences_pb"

        /** In `filesDir/datastore`, where DataStore's own helper puts its files: the `file` domain backup excludes. */
        fun inFiles(filesDir: File): DataStorePreferencesRepository = at(File(filesDir, "datastore/$FILE_NAME"))

        /** [scope] runs DataStore's reads and writes; tests cancel it before opening the file again. */
        internal fun at(
            file: File,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = DataStorePreferencesRepository(
            PreferenceDataStoreFactory.create(
                // A damaged file reads as the defaults and is replaced, or every later save would fail too
                // (ADR-0089 §7). It holds two choices; the saga's store is never replaced (ADR-0088).
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = { file },
            ),
        )
    }
}

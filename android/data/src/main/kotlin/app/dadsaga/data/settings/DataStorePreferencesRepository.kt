package app.dadsaga.data.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.application.PreferencesRepository
import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Preferences
import kotlinx.coroutines.CoroutineScope
import java.io.File

/**
 * The dad's preferences in Preferences DataStore, in the app's private files (ADR-0030 §3, ADR-0089 §7). One key per
 * field, so a field added later never resets the others; anything missing, unknown, of another type or damaged reads as
 * the default. Build one per process: two DataStores on one file break both.
 */
class DataStorePreferencesRepository internal constructor(
    private val file: SettingsFile,
) : PreferencesRepository {
    override suspend fun fetch(): Preferences {
        val stored = file.read()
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
        file.write {
            it[stringPreferencesKey(APPEARANCE)] = raw(preferences.appearance)
            it[booleanPreferencesKey(HAPTICS)] = preferences.hapticsEnabled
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

        fun inFiles(filesDir: File) = DataStorePreferencesRepository(SettingsFile.inFiles(filesDir, FILE_NAME))

        /** [scope] runs DataStore's reads and writes; tests cancel it before opening the file again. */
        internal fun at(
            file: File,
            scope: CoroutineScope,
        ) = DataStorePreferencesRepository(SettingsFile.at(file, scope))
    }
}

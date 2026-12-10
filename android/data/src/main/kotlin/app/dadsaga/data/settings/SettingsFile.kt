package app.dadsaga.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException

/**
 * One Preferences DataStore file of a port that never throws (ADR-0089 §7): a file that can't be read is empty, a
 * damaged one is empty and replaced, and a write that fails is dropped. Build one per file and process: two DataStores
 * on one file break both. The saga's own store is never replaced (ADR-0088).
 */
internal class SettingsFile private constructor(
    private val store: DataStore<Preferences>,
) {
    /** What is stored, keys compared by name. Read values with `as?`: a typed get casts unchecked. */
    suspend fun read(): Map<Preferences.Key<*>, Any> =
        try {
            store.data.first().asMap()
        } catch (_: IOException) {
            emptyMap()
        }

    /** [change] on what is stored then: writes take turns, so none loses another's. */
    suspend fun write(change: (MutablePreferences) -> Unit) {
        try {
            store.edit(change)
        } catch (_: IOException) {
            // Dropped, as the ports say.
        }
    }

    companion object {
        /**
         * In `filesDir/datastore`, where DataStore's own helper puts its files: the `file` domain, which backup
         * excludes (ADR-0084 §4).
         */
        fun inFiles(
            filesDir: File,
            name: String,
        ): SettingsFile = at(File(filesDir, "datastore/$name"))

        /** [scope] runs DataStore's reads and writes; tests cancel it before opening the file again. */
        fun at(
            file: File,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = SettingsFile(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = { file },
            ),
        )
    }
}

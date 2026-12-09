package app.dadsaga.data.reminder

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
 * The weekly reminder's own file, `filesDir/datastore/weekly_reminder.preferences_pb` (ADR-0110 §5): its settings, the
 * due times of the notes and whether the dad was asked for notifications. Not the preferences file: the reminder is no
 * part of the saga or a copy, and a save in one must not rewrite the other's keys. Build one per process: two
 * DataStores on one file break both (ADR-0089 §7). A damaged file reads as empty and is replaced.
 */
class ReminderDataStore internal constructor(
    private val store: DataStore<Preferences>,
) {
    /** What is stored, keys compared by name; empty when the file can't be read. */
    internal suspend fun read(): Map<Preferences.Key<*>, Any> =
        try {
            store.data.first().asMap()
        } catch (_: IOException) {
            emptyMap()
        }

    /** A write that fails is dropped: nothing here is worth an error on the dad's screen (ADR-0110 §5). */
    internal suspend fun write(change: (MutablePreferences) -> Unit) {
        try {
            store.edit(change)
        } catch (_: IOException) {
            // Dropped, as the port says.
        }
    }

    companion object {
        const val FILE_NAME = "weekly_reminder.preferences_pb"

        /** In `filesDir/datastore`, beside the preferences: the `file` domain backup excludes (ADR-0084 §4). */
        fun inFiles(filesDir: File): ReminderDataStore = at(File(filesDir, "datastore/$FILE_NAME"))

        /** [scope] runs DataStore's reads and writes; tests cancel it before opening the file again. */
        internal fun at(
            file: File,
            scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) = ReminderDataStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = { file },
            ),
        )
    }
}

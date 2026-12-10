package app.dadsaga.data.reminder

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import app.dadsaga.data.settings.SettingsFile
import kotlinx.coroutines.CoroutineScope
import java.io.File

/**
 * The weekly reminder's own file, `filesDir/datastore/weekly_reminder.preferences_pb` (ADR-0111 §5): its settings, the
 * due times of the notes and whether the dad was asked for notifications. Not the preferences file: the reminder is no
 * part of the saga or a copy, and a save in one must not rewrite the other's keys. Build one per process. A damaged
 * file reads as empty and is replaced, and a write that fails is dropped ([SettingsFile]).
 */
class ReminderDataStore internal constructor(
    private val file: SettingsFile,
) {
    internal suspend fun read(): Map<Preferences.Key<*>, Any> = file.read()

    internal suspend fun write(change: (MutablePreferences) -> Unit) = file.write(change)

    companion object {
        const val FILE_NAME = "weekly_reminder.preferences_pb"

        fun inFiles(filesDir: File) = ReminderDataStore(SettingsFile.inFiles(filesDir, FILE_NAME))

        /** [scope] runs DataStore's reads and writes; tests cancel it before opening the file again. */
        internal fun at(
            file: File,
            scope: CoroutineScope,
        ) = ReminderDataStore(SettingsFile.at(file, scope))
    }
}

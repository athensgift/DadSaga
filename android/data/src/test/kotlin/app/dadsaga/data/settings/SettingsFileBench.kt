package app.dadsaga.data.settings

import androidx.datastore.preferences.core.MutablePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import java.io.File

/**
 * A DataStore file opened again and again, as relaunches do: each [open] closes the last one first, since two
 * DataStores on one file break both.
 */
internal class SettingsFileBench(
    val file: File,
) {
    private var scope: CoroutineScope? = null

    suspend fun open(): SettingsFile {
        close()
        val next = CoroutineScope(Dispatchers.IO + Job())
        scope = next
        return SettingsFile.at(file, next)
    }

    suspend fun close() {
        scope?.coroutineContext?.get(Job)?.cancelAndJoin()
        scope = null
    }

    /** Raw keys, as a file from elsewhere might hold them. */
    suspend fun seed(write: (MutablePreferences) -> Unit) = open().write(write)

    /** What the file holds, by key name. */
    suspend fun stored(): Map<String, Any> = open().read().mapKeys { it.key.name }

    /** Bytes that are no DataStore file. */
    suspend fun damage() {
        close()
        file.parentFile.mkdirs()
        file.writeBytes(ByteArray(64) { 0x42 })
    }
}

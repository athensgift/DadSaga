package app.dadsaga.data.settings

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * The Swift core's `PreferencesRepositoryTests` over a real DataStore file, and Kotlin's own cases for what a file can
 * hold that `UserDefaults` can't (ADR-0089 §7). Each repository runs in a scope of its own; "a new repository" closes
 * the last one first, as a relaunch does, since two DataStores on one file break both.
 */
class PreferencesRepositoryTests {
    @TempDir
    lateinit var directory: File

    private val file: File get() = directory.resolve("datastore/${DataStorePreferencesRepository.FILE_NAME}")

    private var scope: CoroutineScope? = null

    @AfterEach
    fun close() =
        runTest {
            closeLast()
        }

    private suspend fun closeLast() {
        scope?.coroutineContext?.get(Job)?.cancelAndJoin()
        scope = null
    }

    private suspend fun makeRepository(at: File = file): DataStorePreferencesRepository {
        closeLast()
        val next = CoroutineScope(Dispatchers.IO + Job())
        scope = next
        return DataStorePreferencesRepository.at(at, next)
    }

    /** Writes raw keys through a DataStore of the test's own, closed before the repository opens the file. */
    private suspend fun seed(write: (MutablePreferences) -> Unit) {
        closeLast()
        val seeding = CoroutineScope(Dispatchers.IO + Job())
        PreferenceDataStoreFactory.create(scope = seeding, produceFile = { file }).edit(write)
        seeding.coroutineContext[Job]?.cancelAndJoin()
    }

    @Test
    fun `given nothing saved, when fetching, then it follows the phone with haptics on`() =
        runTest {
            assertEquals(Preferences.DEFAULT, makeRepository().fetch())
        }

    @Test
    fun `given each appearance with haptics off, when a new repository reads it, then it comes back`() =
        runTest {
            for (appearance in Appearance.entries) {
                val preferences = Preferences(appearance = appearance, hapticsEnabled = false)
                makeRepository().save(preferences)
                assertEquals(preferences, makeRepository().fetch())
            }
        }

    @Test
    fun `given an unknown stored appearance, when fetching, then it reads as Automatic and haptics are kept`() =
        runTest {
            seed {
                it[stringPreferencesKey("preferences.appearance")] = "sepia"
                it[booleanPreferencesKey("preferences.haptics")] = false
            }

            assertEquals(Preferences(Appearance.SYSTEM, hapticsEnabled = false), makeRepository().fetch())
        }

    @Test
    fun `given only an appearance was ever stored, when fetching, then haptics are on`() =
        runTest {
            seed { it[stringPreferencesKey("preferences.appearance")] = "dark" }

            assertEquals(Preferences(Appearance.DARK, hapticsEnabled = true), makeRepository().fetch())
        }

    /** Kotlin only: a file `UserDefaults` would never hand back. Without the corruption handler every save fails. */
    @Test
    fun `given a damaged preferences file, when fetching, then the defaults, and a save after it is kept`() =
        runTest {
            file.parentFile.mkdirs()
            file.writeBytes(ByteArray(64) { 0x42 })

            assertEquals(Preferences.DEFAULT, makeRepository().fetch())
            val dark = Preferences(Appearance.DARK, hapticsEnabled = false)
            makeRepository().save(dark)
            assertEquals(dark, makeRepository().fetch())
        }

    /** Kotlin only: a typed get would throw on a value of another type; Swift's `as? Bool` reads it as missing. */
    @Test
    fun `given a value of another type under a key, when fetching, then that field is its default, the other kept`() =
        runTest {
            seed {
                it[stringPreferencesKey("preferences.haptics")] = "yes"
                it[stringPreferencesKey("preferences.appearance")] = "dark"
            }

            assertEquals(Preferences(Appearance.DARK, hapticsEnabled = true), makeRepository().fetch())
        }

    /** Kotlin only: the port never throws (ADR-0087 §1), even where no file can be written. */
    @Test
    fun `given a folder that can't hold the file, when saving and fetching, then neither throws`() =
        runTest {
            val blocker = directory.resolve("blocked")
            blocker.writeText("a file, not a folder")
            val unusable = blocker.resolve(DataStorePreferencesRepository.FILE_NAME)

            makeRepository(unusable).save(Preferences(Appearance.DARK, hapticsEnabled = false))
            assertEquals(Preferences.DEFAULT, makeRepository(unusable).fetch())
        }
}

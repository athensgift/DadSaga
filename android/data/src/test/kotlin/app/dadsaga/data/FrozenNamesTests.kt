package app.dadsaga.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.data.persistence.FilePhotoStore
import app.dadsaga.data.persistence.LocalStore
import app.dadsaga.data.reminder.AlarmNotificationScheduler
import app.dadsaga.data.reminder.DataStoreReminderSettingsRepository
import app.dadsaga.data.reminder.FakeAlarms
import app.dadsaga.data.reminder.FakeNotifications
import app.dadsaga.data.reminder.ReminderDataStore
import app.dadsaga.data.settings.DataStorePreferencesRepository
import app.dadsaga.data.settings.DataStoreSagaFilmChoicesRepository
import app.dadsaga.data.settings.DataStoreSagaOfferRepository
import app.dadsaga.data.settings.SettingsFileBench
import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.domain.Appearance
import app.dadsaga.domain.Preferences
import app.dadsaga.domain.WeeklyReminder
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDateTime

/**
 * The names Android 1.0 froze (ADR-0089 §8, ADR-0083 §4), and the weekly reminder's file (ADR-0111 §5), which phones
 * hold the same way: written here as literals, never through the constants the code uses. A file written where a
 * phone's 1.0 left it, under its keys and with values other than the defaults, is read through the app's own entry
 * point (`inFiles`, `moments`). A renamed constant fails here until a migration moves what phones hold. The database's
 * own name is `:data`'s constant; its folder is the system's (`getDatabasePath` in `:app`).
 */
class FrozenNamesTests {
    @TempDir
    lateinit var filesDir: File

    @Test
    fun `given the store, when the app names its file, then it is the name 1-0 gave it`() {
        assertEquals("DadSaga.db", LocalStore.FILE_NAME)
    }

    @Test
    fun `given a photo where 1-0 keeps it, when the app's photo store reads, then it finds it`() =
        runTest {
            val id = "5A1D3C2B-0E4F-4A6B-8C7D-9E0F1A2B3C4D"
            val bytes = byteArrayOf(1, 2, 3)
            filesDir.resolve("MomentPhotos").mkdirs()
            filesDir.resolve("MomentPhotos/$id.jpg").writeBytes(bytes)

            val store = FilePhotoStore.moments(filesDir)

            assertEquals(listOf(id), store.storedPhotos().map { it.id })
            assertArrayEquals(bytes, store.storedData(id))
        }

    @Test
    fun `given the preferences where 1-0 keeps them, when the app reads them, then it gets them`() =
        runTest {
            seed("datastore/preferences.preferences_pb") {
                it[stringPreferencesKey("preferences.appearance")] = "dark"
                it[booleanPreferencesKey("preferences.haptics")] = false
            }

            val read = DataStorePreferencesRepository.inFiles(filesDir).fetch()

            assertEquals(Preferences(appearance = Appearance.DARK, hapticsEnabled = false), read)
        }

    @Test
    fun `given the light appearance as 1-0 stores it, when the app reads it, then it is light`() =
        runTest {
            seed("datastore/preferences.preferences_pb") {
                it[stringPreferencesKey("preferences.appearance")] = "light"
            }

            val read = DataStorePreferencesRepository.inFiles(filesDir).fetch()

            assertEquals(Appearance.LIGHT, read.appearance)
        }

    @Test
    fun `given the weekly reminder where 1-0 keeps it, when the app reads it, then it gets it`() =
        runTest {
            seed("datastore/weekly_reminder.preferences_pb") {
                it[booleanPreferencesKey("reminder.enabled")] = true
                it[intPreferencesKey("reminder.weekday")] = 2
                it[intPreferencesKey("reminder.hour")] = 21
                it[intPreferencesKey("reminder.minute")] = 30
                it[booleanPreferencesKey("reminder.wasOffered")] = true
                it[stringPreferencesKey("reminder.noteTimes")] = "2026-11-28T10:00"
                it[booleanPreferencesKey("notifications.asked")] = true
            }

            val store = ReminderDataStore.inFiles(filesDir)
            val settings = DataStoreReminderSettingsRepository(store)
            val scheduler = AlarmNotificationScheduler(store, FakeAlarms(), FakeNotifications(enabled = false))

            assertEquals(
                WeeklyReminder.of(isEnabled = true, weekday = 2, hour = 21, minute = 30, wasOffered = true),
                settings.fetch(),
            )
            assertEquals(listOf(LocalDateTime.of(2026, 11, 28, 10, 0)), settings.noteTimes())
            assertEquals(NotificationAuthorization.DENIED, scheduler.authorization())
        }

    @Test
    fun `given the film's offers where 1-0 keeps them, when the app reads them, then it gets them`() =
        runTest {
            seed("datastore/saga_offers.preferences_pb") {
                it[booleanPreferencesKey("sagaOffer.answered.eleni/birthday/1")] = true
            }

            val read = DataStoreSagaOfferRepository.inFiles(filesDir).answeredOccasionIDs()

            assertEquals(setOf("eleni/birthday/1"), read)
        }

    @Test
    fun `given the film's choices where 1-0 keeps them, when the app reads them, then it gets them`() =
        runTest {
            seed("datastore/saga_film.preferences_pb") {
                it[booleanPreferencesKey("sagaFilm.showsDates")] = false
                it[stringPreferencesKey("sagaFilm.soundtrackID")] = "music-box-lullaby"
            }

            val choices = DataStoreSagaFilmChoicesRepository.inFiles(filesDir)

            assertEquals(false, choices.showsDates())
            assertEquals("music-box-lullaby", choices.soundtrackID())
        }

    /** Written through a DataStore of the test's own, closed before the app's opens the file. */
    private suspend fun seed(
        path: String,
        write: (MutablePreferences) -> Unit,
    ) {
        val bench = SettingsFileBench(filesDir.resolve(path))
        bench.seed(write)
        bench.close()
    }
}

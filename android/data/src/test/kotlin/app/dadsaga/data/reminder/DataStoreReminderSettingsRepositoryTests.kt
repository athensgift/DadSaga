package app.dadsaga.data.reminder

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.domain.WeeklyReminder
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
import java.time.LocalDateTime

/**
 * The Swift core's `ReminderSettingsRepositoryTests` ("Reminder settings in UserDefaults") over a real DataStore file,
 * and Kotlin's own cases for what a file can hold. "A new repository" closes the last one first, as a relaunch does.
 */
class DataStoreReminderSettingsRepositoryTests {
    @TempDir
    lateinit var directory: File

    private val file: File get() = directory.resolve("datastore/${ReminderDataStore.FILE_NAME}")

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

    private suspend fun makeStore(): ReminderDataStore {
        closeLast()
        val next = CoroutineScope(Dispatchers.IO + Job())
        scope = next
        return ReminderDataStore.at(file, next)
    }

    private suspend fun makeRepository() = DataStoreReminderSettingsRepository(makeStore())

    private suspend fun seed(write: (MutablePreferences) -> Unit) {
        closeLast()
        val seeding = CoroutineScope(Dispatchers.IO + Job())
        PreferenceDataStoreFactory.create(scope = seeding, produceFile = { file }).edit(write)
        seeding.coroutineContext[Job]?.cancelAndJoin()
    }

    @Test
    fun `given nothing saved, when fetching, then it is off on Saturday at 10 00 and not offered`() =
        runTest {
            assertEquals(WeeklyReminder.DEFAULT, makeRepository().fetch())
        }

    @Test
    fun `given saved settings, when a new repository reads them, then they come back, after delete the default`() =
        runTest {
            val reminder = WeeklyReminder.of(isEnabled = true, weekday = 1, hour = 18, minute = 30, wasOffered = true)
            makeRepository().save(reminder)

            assertEquals(reminder, makeRepository().fetch())

            makeRepository().deleteAll()
            assertEquals(WeeklyReminder.DEFAULT, makeRepository().fetch())
        }

    @Test
    fun `given saved note times, when a new repository reads them, then they come back, after delete none`() =
        runTest {
            val times = listOf(LocalDateTime.of(2026, 11, 28, 10, 0), LocalDateTime.of(2026, 12, 5, 10, 0))
            assertEquals(emptyList<LocalDateTime>(), makeRepository().noteTimes())

            makeRepository().saveNoteTimes(times)
            assertEquals(times, makeRepository().noteTimes())

            makeRepository().deleteAll()
            assertEquals(emptyList<LocalDateTime>(), makeRepository().noteTimes())
        }

    /** Kotlin only: start over deletes the reminder, and the system still knows the dad was asked (ADR-0110 §4). */
    @Test
    fun `given the dad was asked, when the settings are deleted, then he still counts as asked`() =
        runTest {
            val store = makeStore()
            AlarmNotificationScheduler(store, FakeAlarms(), FakeNotifications(enabled = false)).recordAsked()

            DataStoreReminderSettingsRepository(store).deleteAll()

            val scheduler = AlarmNotificationScheduler(makeStore(), FakeAlarms(), FakeNotifications(enabled = false))
            assertEquals(NotificationAuthorization.DENIED, scheduler.authorization())
        }

    /** Kotlin only: a value of another type, or out of range, reads as the default or clamped; the rest is kept. */
    @Test
    fun `given a stored value of another type and a damaged time, when fetching, then the rest still reads`() =
        runTest {
            seed {
                it[stringPreferencesKey("reminder.weekday")] = "Saturday"
                it[intPreferencesKey("reminder.hour")] = 31
                it[intPreferencesKey("reminder.minute")] = 15
                it[stringPreferencesKey("reminder.noteTimes")] = "2026-11-28T10:00,not a time"
            }

            val repository = makeRepository()

            assertEquals(WeeklyReminder.DEFAULT.changed(hour = 23, minute = 15), repository.fetch())
            assertEquals(listOf(LocalDateTime.of(2026, 11, 28, 10, 0)), repository.noteTimes())
        }

    /** Kotlin only: a damaged file reads as the defaults and is replaced, so the next save sticks (ADR-0089 §7). */
    @Test
    fun `given a damaged file, when fetching and saving, then it reads as the default and the save is kept`() =
        runTest {
            file.parentFile.mkdirs()
            file.writeBytes(ByteArray(64) { 0x7f })

            assertEquals(WeeklyReminder.DEFAULT, makeRepository().fetch())
            val on = WeeklyReminder.DEFAULT.changed(isEnabled = true)
            makeRepository().save(on)
            assertEquals(on, makeRepository().fetch())
        }
}

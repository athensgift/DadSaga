package app.dadsaga.data.reminder

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.application.ReminderSettingsRepository
import app.dadsaga.domain.WeeklyReminder
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

/**
 * The weekly reminder's settings and its notes' due times in [ReminderDataStore] (ADR-0024 §4, ADR-0111 §5). One key
 * per field; anything missing, of another type or damaged reads as the default. It never throws: a save that fails is
 * dropped.
 */
class DataStoreReminderSettingsRepository(
    private val store: ReminderDataStore,
) : ReminderSettingsRepository {
    override suspend fun fetch(): WeeklyReminder {
        val stored = store.read()
        val default = WeeklyReminder.DEFAULT
        // Through the map and `as?`, never a typed get, which casts unchecked (as `DataStorePreferencesRepository`).
        return WeeklyReminder.of(
            isEnabled = stored[ENABLED] as? Boolean ?: default.isEnabled,
            weekday = stored[WEEKDAY] as? Int ?: default.weekday,
            hour = stored[HOUR] as? Int ?: default.hour,
            minute = stored[MINUTE] as? Int ?: default.minute,
            wasOffered = stored[WAS_OFFERED] as? Boolean ?: default.wasOffered,
        )
    }

    override suspend fun save(reminder: WeeklyReminder) {
        store.write {
            it[ENABLED] = reminder.isEnabled
            it[WEEKDAY] = reminder.weekday
            it[HOUR] = reminder.hour
            it[MINUTE] = reminder.minute
            it[WAS_OFFERED] = reminder.wasOffered
        }
    }

    /** A time that doesn't read as one is left out, so one damaged value never costs the others. */
    override suspend fun noteTimes(): List<LocalDateTime> {
        val text = store.read()[NOTE_TIMES] as? String ?: return emptyList()
        return text.split(SEPARATOR).filter { it.isNotEmpty() }.mapNotNull { parse(it) }
    }

    override suspend fun saveNoteTimes(times: List<LocalDateTime>) {
        store.write { it[NOTE_TIMES] = times.joinToString(SEPARATOR) { time -> time.toString() } }
    }

    /** The settings and the times; that the dad was asked stays, as the system keeps his answer (ADR-0111 §4). */
    override suspend fun deleteAll() {
        store.write { stored -> REMINDER_KEYS.forEach { stored.remove(it) } }
    }

    private fun parse(text: String): LocalDateTime? =
        try {
            LocalDateTime.parse(text)
        } catch (_: DateTimeParseException) {
            null
        }

    internal companion object {
        val ENABLED = booleanPreferencesKey("reminder.enabled")
        val WEEKDAY = intPreferencesKey("reminder.weekday")
        val HOUR = intPreferencesKey("reminder.hour")
        val MINUTE = intPreferencesKey("reminder.minute")
        val WAS_OFFERED = booleanPreferencesKey("reminder.wasOffered")

        /** ISO local date-times with no zone ("2026-11-28T10:00"), one text: the wall clock, as ADR-0072 §3 says. */
        val NOTE_TIMES = stringPreferencesKey("reminder.noteTimes")
        private const val SEPARATOR = ","

        val REMINDER_KEYS: List<Preferences.Key<*>> = listOf(ENABLED, WEEKDAY, HOUR, MINUTE, WAS_OFFERED, NOTE_TIMES)
    }
}

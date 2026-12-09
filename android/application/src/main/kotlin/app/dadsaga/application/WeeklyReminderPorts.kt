package app.dadsaga.application

import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.WeeklyReminder
import java.time.Instant
import java.time.LocalDateTime

/** Port for the dad's weekly reminder settings (ADR-0024, ADR-0111 §4). */
interface ReminderSettingsRepository {
    /** [WeeklyReminder.DEFAULT] until something was saved. */
    suspend fun fetch(): WeeklyReminder

    suspend fun save(reminder: WeeklyReminder)

    /**
     * When the notes last scheduled are due ([PendingReminder.time]), and this week's if it has arrived: the next
     * reschedule tells from them that this week has had its note. Empty until something was scheduled.
     */
    suspend fun noteTimes(): List<LocalDateTime>

    suspend fun saveNoteTimes(times: List<LocalDateTime>)

    /** The settings and the times. Only starting over uses this. */
    suspend fun deleteAll()
}

/** What the system currently allows. */
enum class NotificationAuthorization {
    /** The dad has never been asked. */
    NOT_DETERMINED,
    DENIED,
    ALLOWED,
}

/**
 * One notification waiting to be delivered.
 *
 * @property time the wall-clock day and time it is due, with no time zone: what the clock reads at [due] in the
 *   phone's zone, saved as a note time and read back by `WallClock.readBack`, so it is "due by the clock on the wall"
 *   (ADR-0072 §3).
 * @property due the moment it is set for. iOS lets the system turn [time] into a moment; Android needs it now
 *   (ADR-0111 §4.3).
 * @property link what a tap opens.
 */
data class PendingReminder(
    val time: LocalDateTime,
    val due: Instant,
    val title: String,
    val body: String,
    val link: AppLink.Quest,
)

/**
 * Port for the system's local notifications. Nothing leaves the device (ADR-0004). The system's permission dialog
 * needs an Activity, so no use case asks: the screen does, then tells [UpdateWeeklyReminderUseCase.permissionAnswered]
 * (ADR-0111 §4.1).
 */
interface NotificationScheduler {
    suspend fun authorization(): NotificationAuthorization

    /**
     * The dad was shown the system's dialog, whatever he answered: from now on a refusal is
     * [NotificationAuthorization.DENIED], not [NotificationAuthorization.NOT_DETERMINED].
     */
    suspend fun recordAsked()

    /** Removes every DadSaga notification still waiting and schedules these instead. */
    suspend fun replacePending(reminders: List<PendingReminder>)

    /** Removes DadSaga's notifications already shown, when the family they name changed. */
    suspend fun removeDelivered()
}

/** Port for the words of the weekly notification, in the dad's language. Presentation implements it. */
interface ReminderTextProvider {
    fun title(): String

    /** @param childName only when there are several children. */
    fun body(
        questTitle: LocalizedText,
        childName: String?,
    ): String
}

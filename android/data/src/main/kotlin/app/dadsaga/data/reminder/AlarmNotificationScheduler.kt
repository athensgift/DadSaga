package app.dadsaga.data.reminder

import androidx.datastore.preferences.core.booleanPreferencesKey
import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.application.NotificationScheduler
import app.dadsaga.application.PendingReminder

/**
 * The weekly notes as `AlarmManager` alarms (ADR-0110 §2, §5). Android has no "never asked", so the app records that it
 * asked, in the reminder's own file.
 */
class AlarmNotificationScheduler(
    private val store: ReminderDataStore,
    private val alarms: AlarmPort,
    private val notifications: ReminderNotifications,
) : NotificationScheduler {
    /**
     * Allowed while the system shows the notes; otherwise never asked until the dad answered the dialog once. A channel
     * he turned off in the system counts as allowed and shows nothing: that is his choice (ADR-0110 §5).
     */
    override suspend fun authorization(): NotificationAuthorization =
        when {
            notifications.enabled() -> NotificationAuthorization.ALLOWED
            store.read()[ASKED] as? Boolean == true -> NotificationAuthorization.DENIED
            else -> NotificationAuthorization.NOT_DETERMINED
        }

    override suspend fun recordAsked() {
        store.write { it[ASKED] = true }
    }

    /**
     * Cancels the four, then sets one per note, at most four: none when the reminder is off or not allowed. The
     * channel exists, in the app's language, before any alarm can go off.
     */
    override suspend fun replacePending(reminders: List<PendingReminder>) {
        for (index in 0 until AlarmPort.SLOTS) alarms.cancel(index)
        if (reminders.isEmpty()) return
        notifications.ensureChannel()
        reminders.take(AlarmPort.SLOTS).forEachIndexed { index, reminder ->
            val note = PendingNote(index, reminder.title, reminder.body, reminder.link.url)
            alarms.set(index, reminder.due.toEpochMilli(), note)
        }
    }

    override suspend fun removeDelivered() {
        notifications.removeDelivered()
    }

    internal companion object {
        /** That the dad was shown the system's dialog once. Start over keeps it, as the system keeps his answer. */
        val ASKED = booleanPreferencesKey("notifications.asked")
    }
}

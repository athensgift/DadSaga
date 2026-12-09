package app.dadsaga.data.reminder

import androidx.datastore.preferences.core.booleanPreferencesKey
import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.application.NotificationScheduler
import app.dadsaga.application.PendingReminder

/**
 * The weekly notes as `AlarmManager` alarms (ADR-0111 §2, §5). Android has no "never asked", so the app records that it
 * asked, in the reminder's own file.
 */
class AlarmNotificationScheduler(
    private val store: ReminderDataStore,
    private val alarms: AlarmPort,
    private val notifications: ReminderNotifications,
) : NotificationScheduler {
    /**
     * Allowed while the system shows the notes; otherwise never asked until the dad answered the dialog once. A channel
     * he turned off in the system counts as allowed and shows nothing: that is his choice (ADR-0111 §5).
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
        dropFailure {
            for (index in 0 until AlarmPort.SLOTS) alarms.cancel(index)
            if (reminders.isEmpty()) return@dropFailure
            notifications.ensureChannel()
            reminders.take(AlarmPort.SLOTS).forEachIndexed { index, reminder ->
                val due = reminder.due.toEpochMilli()
                alarms.set(index, due, PendingNote(index, reminder.title, reminder.body, reminder.link.url, due))
            }
        }
    }

    override suspend fun removeDelivered() {
        dropFailure { notifications.removeDelivered() }
    }

    /**
     * The system's services refusing a call is dropped, as Swift's port drops it: the start over, restore or family
     * edit that renews the notes has already committed, and its tidy-up must still run (ADR-0087 §4). The next run sets
     * the notes again.
     */
    @Suppress("SwallowedException")
    private inline fun dropFailure(call: () -> Unit) {
        try {
            call()
        } catch (_: RuntimeException) {
            // Dropped, as the port's callers expect.
        }
    }

    internal companion object {
        /** That the dad was shown the system's dialog once. Start over keeps it, as the system keeps his answer. */
        val ASKED = booleanPreferencesKey("notifications.asked")
    }
}

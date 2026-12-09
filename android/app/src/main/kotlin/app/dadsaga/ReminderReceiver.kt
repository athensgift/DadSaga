package app.dadsaga

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.dadsaga.data.reminder.PendingNote
import java.util.TimeZone

/**
 * The weekly reminder's one receiver (ADR-0111 §6, §10), not exported. A note's own alarm reaches it by an explicit
 * intent and it shows the note it carries, opening no database. The system's broadcasts that clear or move the alarms
 * (a restart, a clock set, a zone changed, a system language changed) have it set the notes again, within
 * [AppContainer.SYSTEM_RUN_LIMIT_MILLIS]; a run that doesn't finish is repeated when the app next leaves the
 * foreground.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val container = (context.applicationContext as DadSagaApplication).container
        when (intent.action) {
            PendingNote.ACTION_NOTE_DUE -> {
                // A note whose week is over (the clock was set forward past it) is never shown.
                PendingNote
                    .from(intent)
                    ?.takeUnless { it.isPast(System.currentTimeMillis()) }
                    ?.let(container.reminderNotifier::post)
            }

            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            -> {
                // The process may still hold the old zone: the notes are set in the new one (ADR-0111 §6).
                if (intent.action == Intent.ACTION_TIMEZONE_CHANGED) TimeZone.setDefault(null)
                val renamesChannel = intent.action == Intent.ACTION_LOCALE_CHANGED
                container.rescheduleReminders(goAsync(), renamesChannel)
            }
        }
    }
}

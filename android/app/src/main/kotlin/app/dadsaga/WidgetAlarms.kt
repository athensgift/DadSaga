package app.dadsaga

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.Instant

/**
 * The widget's two alarms (ADR-0114 §8), set by every load: one for the week's end, when the quest changes, and one to
 * read again after a read that failed. Each has its own request code, so one widget's good read doesn't replace
 * another's retry. Inexact, and no wake-up: a phone asleep shows no widget. A broadcast to [ReminderReceiver], which
 * has the widgets drawn again.
 */
internal class WidgetAlarms(
    context: Context,
) {
    private val context = context.applicationContext
    private val alarms = this.context.getSystemService(AlarmManager::class.java)

    /** Sets, or moves, the week's alarm; the retry's only when [retryAt] says so. */
    fun set(
        weekEnd: Instant,
        retryAt: Instant?,
    ) {
        set(WEEK, weekEnd)
        retryAt?.let { set(RETRY, it) }
    }

    fun cancel() {
        for (code in listOf(WEEK, RETRY)) {
            val pending = pending(code, PendingIntent.FLAG_NO_CREATE) ?: continue
            alarms.cancel(pending)
            pending.cancel()
        }
    }

    private fun set(
        code: Int,
        at: Instant,
    ) {
        val pending = pending(code, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        alarms.setAndAllowWhileIdle(AlarmManager.RTC, at.toEpochMilli(), pending)
    }

    private fun pending(
        code: Int,
        flag: Int,
    ): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            code,
            Intent(ACTION_REFRESH_DUE).setClass(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or flag,
        )

    companion object {
        const val ACTION_REFRESH_DUE = "app.dadsaga.action.WIDGET_REFRESH_DUE"
        const val WEEK = 0
        const val RETRY = 1
    }
}

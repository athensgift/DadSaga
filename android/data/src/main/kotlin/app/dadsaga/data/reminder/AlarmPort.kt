package app.dadsaga.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** The one seam over `AlarmManager` (ADR-0111 §5): a note's alarm by its index, 0 to [SLOTS] - 1. */
interface AlarmPort {
    /** Sets, or replaces, alarm [index] to go off at [atMillis] (the epoch's milliseconds) with [note]. */
    fun set(
        index: Int,
        atMillis: Long,
        note: PendingNote,
    )

    /** Cancels alarm [index], if it is set. */
    fun cancel(index: Int)

    companion object {
        /** Four notes ahead, then silence (ADR-0024 §2): the most alarms the app ever has. */
        const val SLOTS = 4
    }
}

/**
 * Inexact alarms that may go off while the phone idles, `setAndAllowWhileIdle(RTC_WAKEUP)`, no exact-alarm
 * permission (ADR-0111 §2). Each is an immutable broadcast to [receiver], request code = the index: a second one with
 * the same code replaces the first, extras and all.
 */
class AndroidAlarmPort(
    context: Context,
    private val receiver: ComponentName,
) : AlarmPort {
    private val context = context.applicationContext
    private val alarms = this.context.getSystemService(AlarmManager::class.java)

    override fun set(
        index: Int,
        atMillis: Long,
        note: PendingNote,
    ) {
        val pending =
            PendingIntent.getBroadcast(
                context,
                index,
                note.putInto(intent()),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
    }

    override fun cancel(index: Int) {
        val pending =
            PendingIntent.getBroadcast(
                context,
                index,
                intent(),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
            ) ?: return
        alarms.cancel(pending)
        pending.cancel()
    }

    /** Equal for every note (`Intent.filterEquals` ignores extras), so the request code alone tells them apart. */
    private fun intent(): Intent = Intent(PendingNote.ACTION_NOTE_DUE).setComponent(receiver)
}

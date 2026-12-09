package app.dadsaga.data.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** What [AlarmNotificationScheduler] needs of the notifications, a seam for its JVM tests. */
interface ReminderNotifications {
    /** Whether the system shows DadSaga's notifications: `POST_NOTIFICATIONS` granted and not turned off. */
    fun enabled(): Boolean

    /** Creates the weekly channel, or renames it in the app's language now. */
    fun ensureChannel()

    /** Takes away the weekly notes already shown. */
    fun removeDelivered()
}

/**
 * Shows the weekly note (ADR-0111 §5) with the platform's own `Notification.Builder`: no library. One channel,
 * `weekly_quest`, at the default importance (the default sound, ADR-0024 §1), with no badge, no vibration or lights
 * asked for. The note carries no count, no number, no action and no group (ADR-0006).
 *
 * What only `:app` has is passed in: [channelName] in the app's language, read at each use; the [smallIcon]; and
 * [launchIntent], the app's own screen, which a tap opens on whatever it showed (ADR-0111 §9).
 */
class ReminderNotifier(
    context: Context,
    private val channelName: () -> String,
    private val smallIcon: Int,
    private val launchIntent: () -> Intent,
) : ReminderNotifications {
    private val context = context.applicationContext
    private val manager = this.context.getSystemService(NotificationManager::class.java)

    override fun enabled(): Boolean = manager.areNotificationsEnabled()

    /** Its sound, importance and badge are fixed once it exists; running it again only renames it (ADR-0111 §5). */
    override fun ensureChannel() {
        val channel =
            NotificationChannel(CHANNEL_ID, channelName(), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setShowBadge(false)
            }
        manager.createNotificationChannel(channel)
    }

    /** The channel in the app's language now, if it was ever made: the system's language changed (ADR-0111 §6). */
    fun renameChannel() {
        if (manager.getNotificationChannel(CHANNEL_ID) != null) ensureChannel()
    }

    /** Shown only while the system allows it; a banner with the app open, as on iOS. */
    fun post(note: PendingNote) {
        if (!enabled()) return
        ensureChannel()
        val tap =
            PendingIntent.getActivity(
                context,
                note.index,
                launchIntent().putExtra(PendingNote.EXTRA_LINK, note.link),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            Notification
                .Builder(context, CHANNEL_ID)
                .setContentTitle(note.title)
                .setContentText(note.body)
                .setSmallIcon(smallIcon)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build()
        manager.notify(TAG, note.index, notification)
    }

    override fun removeDelivered() {
        manager.activeNotifications
            .filter { it.tag == TAG }
            .forEach { manager.cancel(it.tag, it.id) }
    }

    companion object {
        const val CHANNEL_ID = "weekly_quest"

        /** The weekly notes' tag; each note's id is its index. */
        const val TAG = "weekly-quest"
    }
}

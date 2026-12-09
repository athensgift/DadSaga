package app.dadsaga.data.reminder

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.AppLink
import app.dadsaga.application.PendingReminder
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * The weekly notes on a real system (ADR-0110 §12): the alarms set and cancelled through `AlarmManager`, the channel,
 * a posted note and its removal. Run by hand on the emulator (`./gradlew :data:connectedDebugAndroidTest`); `check`
 * compiles it. The receiver named is a class that doesn't exist here: nothing goes off within the test.
 */
@RunWith(AndroidJUnit4::class)
class ReminderDeviceTests {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val receiver = ComponentName(context, "app.dadsaga.data.reminder.NoReceiver")
    private val alarms = AndroidAlarmPort(context, receiver)
    private val notifier =
        ReminderNotifier(context, { "This week's quest" }, android.R.drawable.ic_popup_reminder) {
            Intent(Intent.ACTION_MAIN).setPackage(context.packageName)
        }
    private val manager = context.getSystemService(NotificationManager::class.java)

    @After
    fun tidy() {
        (0 until AlarmPort.SLOTS).forEach(alarms::cancel)
        notifier.removeDelivered()
        File(context.filesDir, "datastore/${ReminderDataStore.FILE_NAME}").delete()
    }

    private fun waiting(index: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            index,
            Intent(PendingNote.ACTION_NOTE_DUE).setComponent(receiver),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )

    private fun reminder(week: Long) =
        PendingReminder(
            time = LocalDateTime.now().plusWeeks(week + 1),
            due = Instant.now().plus(7 * (week + 1), ChronoUnit.DAYS),
            title = "This week's quest",
            body = "q$week",
            link = AppLink.Quest("q$week", UUID.randomUUID()),
        )

    @Test
    fun givenFourNotes_whenReplacing_thenFourAlarmsWaitAndNoneAfterAnEmptyReplace() =
        runBlocking {
            val sut = AlarmNotificationScheduler(ReminderDataStore.inFiles(context.filesDir), alarms, notifier)

            sut.replacePending((0L..3L).map(::reminder))
            (0 until AlarmPort.SLOTS).forEach { assertNotNull("alarm $it", waiting(it)) }

            sut.replacePending(emptyList())
            (0 until AlarmPort.SLOTS).forEach { assertNull("alarm $it", waiting(it)) }
        }

    @Test
    fun givenNotificationsAllowed_whenANoteIsPosted_thenItShowsWithoutABadgeAndRemovingTakesItAway() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        val note = PendingNote(1, "This week's quest", "Lena · Read a book", AppLink.Quest("q1", UUID.randomUUID()).url)

        notifier.post(note)

        val channel = checkNotNull(manager.getNotificationChannel(ReminderNotifier.CHANNEL_ID))
        assertFalse(channel.canShowBadge())
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
        val shown = manager.activeNotifications.single { it.tag == ReminderNotifier.TAG }
        assertEquals(1, shown.id)
        assertEquals("Lena · Read a book", shown.notification.extras.getString("android.text"))
        assertTrue(shown.notification.contentIntent != null)

        notifier.removeDelivered()
        assertTrue(manager.activeNotifications.none { it.tag == ReminderNotifier.TAG })
    }
}

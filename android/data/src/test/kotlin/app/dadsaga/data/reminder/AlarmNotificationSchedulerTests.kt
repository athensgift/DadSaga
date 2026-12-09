package app.dadsaga.data.reminder

import app.dadsaga.application.AppLink
import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.application.PendingReminder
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
import java.time.Instant
import java.time.LocalDateTime
import java.util.UUID

/** Kotlin only (ADR-0111 §12): the notes as alarms, over a fake `AlarmManager`, and what the system allows. */
class AlarmNotificationSchedulerTests {
    @TempDir
    lateinit var directory: File

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val store: ReminderDataStore by lazy {
        ReminderDataStore.at(directory.resolve("datastore/${ReminderDataStore.FILE_NAME}"), scope)
    }
    private val alarms = FakeAlarms()
    private val lena = UUID.fromString("00000000-0000-4000-8000-00000000000a")

    @AfterEach
    fun close() =
        runTest {
            scope.coroutineContext[Job]?.cancelAndJoin()
        }

    private fun scheduler(notifications: FakeNotifications = FakeNotifications(enabled = true)) =
        AlarmNotificationScheduler(store, alarms, notifications)

    private fun note(week: Int) =
        PendingReminder(
            time = LocalDateTime.of(2026, 11, 21, 10, 0).plusWeeks(week.toLong()),
            due = Instant.parse("2026-11-21T08:00:00Z").plusSeconds(week * WEEK_SECONDS),
            title = "This week's quest",
            body = "Lena · q$week",
            link = AppLink.Quest("q$week", lena),
        )

    @Test
    fun `given four notes, when replacing, then the four alarms are cancelled first and four set with their notes`() =
        runTest {
            val notifications = FakeNotifications(enabled = true)
            val notes = (0..3).map(::note)

            scheduler(notifications).replacePending(notes)

            assertEquals((0..3).map { "cancel $it" }, alarms.calls.take(4))
            assertEquals(notes.indices.map { "set $it" }, alarms.calls.drop(4))
            assertEquals(notes.map { it.due.toEpochMilli() }, alarms.set.values.map { it.first })
            assertEquals(
                PendingNote(
                    2,
                    "This week's quest",
                    "Lena · q2",
                    AppLink.Quest("q2", lena).url,
                    note(2).due.toEpochMilli(),
                ),
                alarms.set[2]?.second,
            )
            assertEquals(1, notifications.channelsEnsured)
        }

    @Test
    fun `given more than four notes, when replacing, then the fifth is never set`() =
        runTest {
            scheduler().replacePending((0..4).map(::note))

            assertEquals(setOf(0, 1, 2, 3), alarms.set.keys)
        }

    @Test
    fun `given notes waiting, when replacing with none, then every alarm is gone and no channel is made`() =
        runTest {
            val notifications = FakeNotifications(enabled = true)
            val scheduler = scheduler(notifications)
            scheduler.replacePending((0..3).map(::note))

            scheduler.replacePending(emptyList())

            assertEquals(emptyMap<Int, Pair<Long, PendingNote>>(), alarms.set)
            assertEquals(1, notifications.channelsEnsured)
        }

    @Test
    fun `given notifications shown or not, when reading what the system allows, then it is one of the three states`() =
        runTest {
            assertEquals(NotificationAuthorization.NOT_DETERMINED, scheduler(FakeNotifications(false)).authorization())
            scheduler(FakeNotifications(false)).recordAsked()
            assertEquals(NotificationAuthorization.DENIED, scheduler(FakeNotifications(false)).authorization())
            assertEquals(NotificationAuthorization.ALLOWED, scheduler(FakeNotifications(true)).authorization())
        }

    @Test
    fun `given shown notes, when removing the delivered, then the notifications are asked to take them away`() =
        runTest {
            val notifications = FakeNotifications(enabled = true)

            scheduler(notifications).removeDelivered()

            assertEquals(1, notifications.removals)
        }

    @Test
    fun `given the system refusing an alarm, when replacing, then nothing is thrown to the change that renews them`() =
        runTest {
            val refusing =
                object : AlarmPort by alarms {
                    override fun set(
                        index: Int,
                        atMillis: Long,
                        note: PendingNote,
                    ): Unit = throw SecurityException("refused")
                }

            AlarmNotificationScheduler(
                store,
                refusing,
                FakeNotifications(enabled = true),
            ).replacePending(listOf(note(0)))

            assertEquals(emptyMap<Int, Pair<Long, PendingNote>>(), alarms.set)
        }

    @Test
    fun `given a note, when its alarm goes off late in its week or after it, then only one in its week shows`() {
        val due = note(0).due.toEpochMilli()
        val pending = PendingNote(0, "This week's quest", "q0", AppLink.Quest("q0", lena).url, due)

        assertEquals(false, pending.isPast(due + HOUR_MILLIS))
        assertEquals(false, pending.isPast(due + WEEK_SECONDS * 1000 - 1))
        assertEquals(true, pending.isPast(due + WEEK_SECONDS * 1000))
    }

    private companion object {
        const val WEEK_SECONDS = 7L * 24 * 60 * 60
        const val HOUR_MILLIS = 60L * 60 * 1000
    }
}

/** `AlarmManager` as the scheduler sees it: what is set, by index, and every call in order. */
internal class FakeAlarms : AlarmPort {
    val set = sortedMapOf<Int, Pair<Long, PendingNote>>()
    val calls = mutableListOf<String>()

    override fun set(
        index: Int,
        atMillis: Long,
        note: PendingNote,
    ) {
        calls += "set $index"
        set[index] = atMillis to note
    }

    override fun cancel(index: Int) {
        calls += "cancel $index"
        set.remove(index)
    }
}

internal class FakeNotifications(
    private val enabled: Boolean,
) : ReminderNotifications {
    var channelsEnsured = 0
        private set
    var removals = 0
        private set

    override fun enabled(): Boolean = enabled

    override fun ensureChannel() {
        channelsEnsured += 1
    }

    override fun removeDelivered() {
        removals += 1
    }
}

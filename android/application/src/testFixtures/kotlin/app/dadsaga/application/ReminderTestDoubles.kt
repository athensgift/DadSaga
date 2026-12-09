package app.dadsaga.application

import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.WeeklyReminder
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime

// The Swift core's `ReminderTestDoubles`, with the system's dialog shown by the test, as the screen shows it
// (ADR-0110 §4.1). Test fixtures, so :data's replay runs the reminder's use cases over them too.

/** How long a slow double takes on its first call: virtual time under `runTest`. */
private const val SLOW_MILLIS = 200L

class FakeReminderSettings : ReminderSettingsRepository {
    var stored: WeeklyReminder? = null
        private set

    private var times: List<LocalDateTime> = emptyList()

    override suspend fun fetch(): WeeklyReminder = stored ?: WeeklyReminder.DEFAULT

    override suspend fun save(reminder: WeeklyReminder) {
        stored = reminder
    }

    override suspend fun noteTimes(): List<LocalDateTime> = times

    override suspend fun saveNoteTimes(times: List<LocalDateTime>) {
        this.times = times
    }

    override suspend fun deleteAll() {
        stored = null
        times = emptyList()
    }
}

/**
 * The system's notifications as Android's scheduler reads them: allowed once the permission is granted, refused once
 * the dad was asked and isn't, never asked before that.
 */
class FakeNotificationScheduler(
    status: NotificationAuthorization,
    private val allowsWhenAsked: Boolean = true,
) : NotificationScheduler {
    private var granted = status == NotificationAuthorization.ALLOWED
    private var asked = status != NotificationAuthorization.NOT_DETERMINED

    var pending: List<PendingReminder> = emptyList()
        private set

    /** How many times the system's dialog was shown. */
    var promptCount = 0
        private set

    /** Notes already shown in the shade. */
    var delivered: List<PendingReminder> = emptyList()
        private set

    override suspend fun authorization(): NotificationAuthorization =
        when {
            granted -> NotificationAuthorization.ALLOWED
            asked -> NotificationAuthorization.DENIED
            else -> NotificationAuthorization.NOT_DETERMINED
        }

    override suspend fun recordAsked() {
        asked = true
    }

    override suspend fun replacePending(reminders: List<PendingReminder>) {
        pending = reminders
    }

    override suspend fun removeDelivered() {
        delivered = emptyList()
    }

    /** The system's dialog, shown by the screen, answered as the test set it. */
    fun showDialog() {
        promptCount += 1
        granted = allowsWhenAsked
    }

    /** A note already in the shade, as an earlier run left it. */
    fun deliver(reminder: PendingReminder) {
        delivered = delivered + reminder
    }

    /** The system showing the next waiting note. */
    fun deliverNext() {
        if (pending.isEmpty()) return
        delivered = delivered + pending.first()
        pending = pending.drop(1)
    }
}

class NoReminders : RenewWeeklyRemindersUseCase {
    override suspend fun execute(date: Instant) = Unit
}

class EnglishReminderText : ReminderTextProvider {
    override fun title(): String = "This week's quest"

    override fun body(
        questTitle: LocalizedText,
        childName: String?,
    ): String = listOfNotNull(childName, questTitle.en).joinToString(" · ")
}

/** Allowed; the first time it is asked for pending notifications it takes a while to add them, like a slow run. */
class SlowFirstScheduler : NotificationScheduler {
    var pending: List<PendingReminder> = emptyList()
        private set

    var calls = 0
        private set

    override suspend fun authorization(): NotificationAuthorization = NotificationAuthorization.ALLOWED

    override suspend fun recordAsked() = Unit

    override suspend fun replacePending(reminders: List<PendingReminder>) {
        calls += 1
        if (calls == 1) delay(SLOW_MILLIS)
        pending = reminders
    }

    override suspend fun removeDelivered() = Unit
}

/** Takes a while to save the first change, like a slow disk. */
class SlowFirstSettings : ReminderSettingsRepository {
    private var stored: WeeklyReminder? = null

    var calls = 0
        private set

    override suspend fun fetch(): WeeklyReminder = stored ?: WeeklyReminder.DEFAULT

    override suspend fun save(reminder: WeeklyReminder) {
        calls += 1
        if (calls == 1) delay(SLOW_MILLIS)
        stored = reminder
    }

    override suspend fun noteTimes(): List<LocalDateTime> = emptyList()

    override suspend fun saveNoteTimes(times: List<LocalDateTime>) = Unit

    override suspend fun deleteAll() {
        stored = null
    }
}

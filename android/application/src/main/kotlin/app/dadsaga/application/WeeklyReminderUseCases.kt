package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.WallClock
import app.dadsaga.domain.WeeklyQuest
import app.dadsaga.domain.WeeklyReminder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime

// The Swift core's weekly reminder use cases (ADR-0024), ported as ADR-0111 §4 says: `Instant` for `Date`,
// `() -> UserCalendar` read at each use for `Calendar.autoupdatingCurrent`, a fair `Mutex` for `SerialQueue`, and no
// authorization request in a use case. A run that has taken its turn finishes, as every write does (ADR-0087 §4).

/** The reminder settings together with what the system allows, for the offer on home and the settings page. */
data class WeeklyReminderStatus(
    val reminder: WeeklyReminder,
    val authorization: NotificationAuthorization,
) {
    /** The offer on home: only while the dad has not answered it and the system has never asked him. */
    val canOffer: Boolean
        get() = !reminder.wasOffered && authorization == NotificationAuthorization.NOT_DETERMINED

    /**
     * Turned on, and the system has never asked: the screen shows the system's dialog, then calls
     * [UpdateWeeklyReminderUseCase.permissionAnswered] (ADR-0111 §4.1).
     */
    val needsPermission: Boolean
        get() = reminder.isEnabled && authorization == NotificationAuthorization.NOT_DETERMINED
}

fun interface GetWeeklyReminderUseCase {
    suspend fun execute(): WeeklyReminderStatus
}

class DefaultGetWeeklyReminderUseCase(
    private val settings: ReminderSettingsRepository,
    private val scheduler: NotificationScheduler,
) : GetWeeklyReminderUseCase {
    override suspend fun execute(): WeeklyReminderStatus =
        WeeklyReminderStatus(settings.fetch(), scheduler.authorization())
}

/**
 * Saves the dad's choice and reschedules. Unlike iOS's it never asks the system: a status that
 * [WeeklyReminderStatus.needsPermission] has the screen show the system's dialog, then call [permissionAnswered].
 */
interface UpdateWeeklyReminderUseCase {
    suspend fun execute(
        reminder: WeeklyReminder,
        date: Instant,
    ): WeeklyReminderStatus

    /** The system's dialog was shown and answered, either way: from now on a refusal is final. Reschedules. */
    suspend fun permissionAnswered(date: Instant): WeeklyReminderStatus
}

class DefaultUpdateWeeklyReminderUseCase(
    private val settings: ReminderSettingsRepository,
    private val scheduler: NotificationScheduler,
    private val schedule: ScheduleWeeklyRemindersUseCase,
) : UpdateWeeklyReminderUseCase {
    /**
     * Runs one change at a time, in the order the dad made them, so an older change can never be saved after a newer
     * one; the answer to the dialog waits its turn too. Fair, so first come first served. The app keeps one instance.
     */
    private val queue = Mutex()

    override suspend fun execute(
        reminder: WeeklyReminder,
        date: Instant,
    ): WeeklyReminderStatus =
        queue.withLock {
            withContext(NonCancellable) {
                val saved = reminder.changed(wasOffered = true)
                settings.save(saved)
                val authorization = scheduler.authorization()
                schedule.execute(date)
                WeeklyReminderStatus(saved, authorization)
            }
        }

    override suspend fun permissionAnswered(date: Instant): WeeklyReminderStatus =
        queue.withLock {
            withContext(NonCancellable) {
                scheduler.recordAsked()
                val authorization = scheduler.authorization()
                schedule.execute(date)
                WeeklyReminderStatus(settings.fetch(), authorization)
            }
        }
}

/**
 * Schedules the next four weekly notifications, each with the quest of its own week (ADR-0024). A week that has had
 * its note gets no other, whatever the dad changes. Run whenever the app leaves the foreground, after every settings
 * change, and when permission or the family changed.
 */
fun interface ScheduleWeeklyRemindersUseCase {
    suspend fun execute(date: Instant)
}

/** @param calendar read on every run: the phone's zone and first weekday change while the app runs. */
class DefaultScheduleWeeklyRemindersUseCase(
    private val settings: ReminderSettingsRepository,
    private val scheduler: NotificationScheduler,
    private val profileRepository: ProfileRepository,
    private val highlights: GetWeeklyHighlightsUseCase,
    private val text: ReminderTextProvider,
    private val calendar: () -> UserCalendar,
) : ScheduleWeeklyRemindersUseCase {
    /**
     * Runs one reschedule at a time, so a slow run can never add its notifications after a newer run cleared them.
     * Fair, so first come first served. The app keeps one instance.
     */
    private val queue = Mutex()

    override suspend fun execute(date: Instant) {
        queue.withLock { withContext(NonCancellable) { reschedule(date, calendar()) } }
    }

    @Suppress("TooGenericExceptionCaught") // Swift's `try?`: whatever the saga's reading throws keeps the notes.
    private suspend fun reschedule(
        date: Instant,
        calendar: UserCalendar,
    ) {
        val arrived = arrivedThisWeek(date, calendar)
        // A saga that cannot be read is not an empty one: the notes already waiting stay as they are (ADR-0026).
        val pending =
            try {
                pendingReminders(date, weekHasNote = arrived.isNotEmpty(), calendar)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return
            }
        scheduler.replacePending(pending)
        settings.saveNoteTimes(arrived + pending.map { it.time })
    }

    /**
     * The notes that were scheduled for this week and are due by now. By the clock on the wall (ADR-0072 §3), each
     * read back as Swift's `Calendar.date(from:)` reads it ([WallClock.readBack]).
     */
    private suspend fun arrivedThisWeek(
        date: Instant,
        calendar: UserCalendar,
    ): List<LocalDateTime> {
        val week = WeeklyQuest.week(date, calendar)
        return settings.noteTimes().filter { time ->
            val due = WallClock.readBack(time, calendar)
            due >= week.start && due <= date
        }
    }

    private suspend fun pendingReminders(
        date: Instant,
        weekHasNote: Boolean,
        calendar: UserCalendar,
    ): List<PendingReminder> {
        val reminder = settings.fetch()
        val allowed = reminder.isEnabled && scheduler.authorization() == NotificationAuthorization.ALLOWED
        // The family is read only when a note may be set, as Swift's `guard` reads it.
        val children = if (allowed) profileRepository.fetchProfile()?.children.orEmpty() else emptyList()
        if (children.isEmpty()) return emptyList()
        val thisWeek = WeeklyQuest.week(date, calendar)
        return reminder
            .nextDates(date, WEEKS_AHEAD, calendar)
            .filterNot { weekHasNote && it < thisWeek.end }
            .mapNotNull { pendingReminder(it, children, calendar) }
    }

    /**
     * The weeks take turns between the children; a child with no quest (past every world) gives the turn to the next.
     * `null` when the quest of the week is already done, or no child has a quest.
     */
    private suspend fun pendingReminder(
        due: Instant,
        children: List<Child>,
        calendar: UserCalendar,
    ): PendingReminder? {
        val start = WeeklyQuest.weekNumber(WeeklyQuest.week(due, calendar), calendar)
        var turn: Pair<Child, WeeklyHighlights.QuestSlot.Suggested>? = null
        for (offset in children.indices) {
            val child = children[Math.floorMod(start + offset, children.size)]
            val found = highlights.execute(child.id, due, photoMaxPixelSize = null)?.quest
            if (found is WeeklyHighlights.QuestSlot.Suggested) {
                turn = child to found
                break
            }
        }
        val (child, found) = turn?.takeUnless { it.second.isDone } ?: return null
        return PendingReminder(
            time = WallClock.time(due, calendar),
            due = due,
            title = text.title(),
            body = text.body(found.quest.title, if (children.size > 1) child.name else null),
            link = AppLink.Quest(found.quest.id, child.id),
        )
    }

    companion object {
        /** A dad who stops opening the app gets this many notes, then silence. */
        const val WEEKS_AHEAD = 4
    }
}

/**
 * Schedules the weekly notes again and takes away those already shown, when the family they name is no longer the
 * same: a note names a child and links to them.
 */
interface RenewWeeklyRemindersUseCase {
    suspend fun execute(date: Instant)
}

/**
 * @param schedule the app's one reschedule, so a run already under way cannot put notes back after this one cleared
 *   them.
 */
class DefaultRenewWeeklyRemindersUseCase(
    private val schedule: ScheduleWeeklyRemindersUseCase,
    private val scheduler: NotificationScheduler,
) : RenewWeeklyRemindersUseCase {
    override suspend fun execute(date: Instant) {
        schedule.execute(date)
        scheduler.removeDelivered()
    }
}

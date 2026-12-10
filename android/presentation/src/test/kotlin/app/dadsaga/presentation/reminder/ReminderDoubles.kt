package app.dadsaga.presentation.reminder

import app.dadsaga.application.GetWeeklyReminderUseCase
import app.dadsaga.application.NotificationAuthorization
import app.dadsaga.application.ScheduleWeeklyRemindersUseCase
import app.dadsaga.application.UpdateWeeklyReminderUseCase
import app.dadsaga.application.WeeklyReminderStatus
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.WeeklyReminder
import app.dadsaga.presentation.onboarding.childScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset

/** A Greek phone's calendar. */
val mondayFirst = UserCalendar(ZoneOffset.UTC, DayOfWeek.MONDAY)

/** The phone already said no, so home never offers the reminder. */
fun TestScope.neverOffered(): ReminderUseCases = FakeReminder(NotificationAuthorization.DENIED).useCases(childScope())

/**
 * iOS's `FakeReminder`: the reminder's settings and what the phone allows, as the use cases would report them. The
 * system's dialog is the test's to show: [allows] is its answer, taken when the screen says it closed.
 */
class FakeReminder(
    var authorization: NotificationAuthorization = NotificationAuthorization.NOT_DETERMINED,
    private val allows: Boolean = true,
) : GetWeeklyReminderUseCase,
    UpdateWeeklyReminderUseCase {
    var reminder: WeeklyReminder = WeeklyReminder.DEFAULT
    val updates = mutableListOf<WeeklyReminder>()
    val schedule = CountingReschedules()

    /** How many times the screen said the dialog closed. */
    var answers = 0
        private set

    /** The store can't keep that the dad was asked. */
    var forgetsAsking = false

    /** While set, each change waits for the test, as a slow disk's would. */
    var holds = false
    val held = mutableListOf<CompletableDeferred<Unit>>()

    override suspend fun execute(): WeeklyReminderStatus = WeeklyReminderStatus(reminder, authorization)

    override suspend fun execute(
        reminder: WeeklyReminder,
        date: Instant,
    ): WeeklyReminderStatus {
        if (holds) CompletableDeferred<Unit>().also { held += it }.await()
        val saved = reminder.changed(wasOffered = true)
        this.reminder = saved
        updates += saved
        return WeeklyReminderStatus(saved, authorization)
    }

    override suspend fun permissionAnswered(date: Instant): WeeklyReminderStatus {
        answers += 1
        if (!forgetsAsking) {
            authorization = if (allows) NotificationAuthorization.ALLOWED else NotificationAuthorization.DENIED
        }
        return execute()
    }

    fun useCases(changes: CoroutineScope) = ReminderUseCases(this, this, schedule, changes)
}

/** How many times the notes were scheduled again. */
class CountingReschedules : ScheduleWeeklyRemindersUseCase {
    var runs = 0
        private set

    override suspend fun execute(date: Instant) {
        runs += 1
    }
}

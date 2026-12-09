package app.dadsaga.presentation.reminder

import app.dadsaga.application.GetWeeklyReminderUseCase
import app.dadsaga.application.ScheduleWeeklyRemindersUseCase
import app.dadsaga.application.UpdateWeeklyReminderUseCase
import app.dadsaga.application.WeeklyReminderStatus
import app.dadsaga.domain.WeeklyReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import java.time.Instant

/**
 * The use cases behind the weekly reminder, shared by home's offer and the settings page (iOS's `ReminderUseCases`).
 *
 * Every change runs in [changes], a scope that outlives the screens: a caller that is cancelled stops waiting for its
 * change, and the change still happens, as iOS's `SerialQueue` has it (ADR-0111 §4).
 *
 * @param changes the container's application scope.
 */
class ReminderUseCases(
    private val get: GetWeeklyReminderUseCase,
    private val update: UpdateWeeklyReminderUseCase,
    private val schedule: ScheduleWeeklyRemindersUseCase,
    private val changes: CoroutineScope,
) {
    suspend fun status(): WeeklyReminderStatus = get.execute()

    suspend fun update(
        reminder: WeeklyReminder,
        date: Instant,
    ): WeeklyReminderStatus = outlivingTheCaller { update.execute(reminder, date) }

    /** Home's offer answered: the reminder on or off, its day and time as they were. */
    suspend fun answerOffer(
        accept: Boolean,
        date: Instant,
    ): WeeklyReminderStatus =
        outlivingTheCaller { update.execute(get.execute().reminder.changed(isEnabled = accept), date) }

    /** The system's dialog was shown and answered, either way. */
    suspend fun permissionAnswered(date: Instant): WeeklyReminderStatus =
        outlivingTheCaller { update.permissionAnswered(date) }

    suspend fun schedule(date: Instant) = outlivingTheCaller { schedule.execute(date) }

    /**
     * Undispatched, so an [update] takes its place in the use case's queue before the caller goes on: two quick changes
     * from the main thread keep their order, which a pool of threads wouldn't promise.
     */
    private suspend fun <T> outlivingTheCaller(change: suspend () -> T): T =
        changes.async(start = CoroutineStart.UNDISPATCHED) { change() }.await()
}

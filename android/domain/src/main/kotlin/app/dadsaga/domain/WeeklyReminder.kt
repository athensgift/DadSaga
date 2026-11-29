package app.dadsaga.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * The dad's choice about the one weekly notification with the quest of the week (ADR-0024). Every value is clamped
 * to a real day and time, on making and on every change, as Swift's `init` and `didSet` clamp: the constructor and
 * `copy` are private, so [of] and [changed] are the only ways in.
 */
@ConsistentCopyVisibility
data class WeeklyReminder private constructor(
    /** Off until the dad says yes. */
    val isEnabled: Boolean,
    /** 1 = Sunday … 7 = Saturday, as the Swift core numbers weekdays; mapped to `DayOfWeek` only in [Weekday]. */
    val weekday: Int,
    val hour: Int,
    val minute: Int,
    /** Whether the dad already answered the offer on home, either way. It is never shown twice. */
    val wasOffered: Boolean,
) {
    /** The same reminder with the values given changed, each clamped. */
    fun changed(
        isEnabled: Boolean = this.isEnabled,
        weekday: Int = this.weekday,
        hour: Int = this.hour,
        minute: Int = this.minute,
        wasOffered: Boolean = this.wasOffered,
    ): WeeklyReminder = of(isEnabled, weekday, hour, minute, wasOffered)

    /**
     * The next [count] times it is due, strictly after [after], one a week, in [calendar]'s time zone.
     *
     * Each is found anew on its own day, seven calendar days after the last, never 7 × 24 hours on: the first moment
     * that day the clock reads `hour:minute`, or, when the clocks skip that time, the moment they jump (never
     * `ZonedDateTime.of`'s shift by the gap's length). Only the time zone is read: the first weekday changes no date.
     * It doesn't read [isEnabled]; the scheduler does.
     */
    fun nextDates(
        after: Instant,
        count: Int,
        calendar: UserCalendar,
    ): List<Instant> {
        if (count <= 0) return emptyList()
        // Never `LocalDate.ofInstant`: API 34, above minSdk 33.
        val today = after.atZone(calendar.timeZone).toLocalDate()
        var first = today.with(TemporalAdjusters.nextOrSame(Weekday.dayOfWeek(weekday)))
        if (due(first, calendar) <= after) first = first.plusDays(DAYS_IN_WEEK)
        return List(count) { week -> due(first.plusDays(DAYS_IN_WEEK * week), calendar) }
    }

    private fun due(
        day: LocalDate,
        calendar: UserCalendar,
    ): Instant {
        val wallClock = LocalDateTime.of(day, LocalTime.of(hour, minute))
        val transition = calendar.timeZone.rules.getTransition(wallClock)
        // In an overlap `atZone` takes the earlier offset, the first time the clock reads it.
        return if (transition != null && transition.isGap) {
            transition.instant
        } else {
            wallClock.atZone(calendar.timeZone).toInstant()
        }
    }

    companion object {
        private const val DAYS_IN_WEEK = 7L
        private const val LAST_HOUR = 23
        private const val LAST_MINUTE = 59

        fun of(
            isEnabled: Boolean,
            weekday: Int,
            hour: Int,
            minute: Int,
            wasOffered: Boolean,
        ): WeeklyReminder =
            WeeklyReminder(
                isEnabled = isEnabled,
                weekday = weekday.coerceIn(1, DAYS_IN_WEEK.toInt()),
                hour = hour.coerceIn(0, LAST_HOUR),
                minute = minute.coerceIn(0, LAST_MINUTE),
                wasOffered = wasOffered,
            )

        /** Saturday 10:00, off, not offered yet. */
        val DEFAULT: WeeklyReminder = of(isEnabled = false, weekday = 7, hour = 10, minute = 0, wasOffered = false)
    }
}

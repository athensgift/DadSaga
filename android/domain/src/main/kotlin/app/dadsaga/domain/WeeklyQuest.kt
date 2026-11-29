package app.dadsaga.domain

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * One quest suggested for a child for a whole calendar week (ADR-0023). Here so far: the weeks themselves, which every
 * weekly rule stands on. The pick comes with Android's 1.3b.
 */
object WeeklyQuest {
    private const val DAYS_IN_WEEK = 7

    /** The fixed day week numbers count from: 1 January 2001, the same day in every time zone. */
    private val fixedDay = checkNotNull(CalendarDay.of(2001, 1, 1))

    /**
     * The calendar week that contains [containing], as the user's calendar defines it (Monday to Sunday in Greece):
     * from the first moment of its first day to the first moment of the next week's. A week with a clock change in it
     * is an hour shorter or longer.
     */
    fun week(
        containing: Instant,
        calendar: UserCalendar,
    ): DateInterval {
        val zone = calendar.timeZone
        val first: LocalDate =
            containing
                .atZone(zone)
                .toLocalDate()
                .with(TemporalAdjusters.previousOrSame(calendar.firstWeekday))
        return DateInterval(first.atStartOfDay(zone).toInstant(), first.plusWeeks(1).atStartOfDay(zone).toInstant())
    }

    /**
     * Weeks elapsed since the week of a fixed day, 1 January 2001: the days between the two weeks' first days, as days
     * on the calendar, over seven, rounded down. No instant is compared, so a clock change, or a day a time zone once
     * skipped, never shifts it. The fixed day is the same one in every time zone, so a trip changes no week's number.
     */
    fun weekNumber(
        week: DateInterval,
        calendar: UserCalendar,
    ): Int {
        val zone = calendar.timeZone
        val reference = week(fixedDay.start(zone), calendar).start
        val days = CalendarDay.of(reference, zone).daysUntil(CalendarDay.of(week.start, zone))
        // Floor, as the Swift core rounds down: between two week starts the count is a multiple of seven but where a
        // zone skipped a week's first day, and no golden can pin that case (contract/README.md).
        return Math.floorDiv(days, DAYS_IN_WEEK)
    }
}

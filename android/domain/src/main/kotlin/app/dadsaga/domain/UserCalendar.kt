package app.dadsaga.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * What the rules read of the phone's calendar, where the Swift core takes a `Calendar`: its time zone, and the day its
 * weeks start on. The calendar system is always Gregorian: the Swift core's weeks are the same under every other
 * (contract/README.md).
 */
data class UserCalendar(
    val timeZone: ZoneId,
    val firstWeekday: DayOfWeek,
)

/** From [start] up to, not including, [end]. */
data class DateInterval(
    val start: Instant,
    val end: Instant,
) {
    init {
        require(end >= start) { "An interval ends after it starts: $start to $end." }
    }

    /** Whether [date] falls in the interval, its end excluded. */
    internal fun holds(date: Instant): Boolean = start <= date && date < end

    companion object {
        /**
         * Stands for Swift's `.distantPast`, an interval with no start. Not the same instant: Foundation's 1 January
         * of year 1 is Julian, two days earlier, so a golden never holds it. Not `Instant.MIN`, which overflows
         * `atZone`.
         */
        val DISTANT_PAST: Instant = Instant.parse("0001-01-01T00:00:00Z")

        /** Swift's `.distantFuture`, an interval with no end. Not `Instant.MAX`, which overflows `atZone`. */
        val DISTANT_FUTURE: Instant = Instant.parse("4001-01-01T00:00:00Z")
    }
}

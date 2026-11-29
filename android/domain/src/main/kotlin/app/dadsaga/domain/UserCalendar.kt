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

    /** Whether [instant] is in it. */
    operator fun contains(instant: Instant): Boolean = instant >= start && instant < end
}

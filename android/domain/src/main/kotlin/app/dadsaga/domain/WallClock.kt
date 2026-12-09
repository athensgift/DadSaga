package app.dadsaga.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * A time read on the wall clock, with no time zone, and the moment it is in the phone's zone (ADR-0110 §3, ADR-0072
 * §3). The weekly note is due "by the clock on the wall": its time is saved as the clock reads it and turned into a
 * moment only when it is needed, in the zone of that moment.
 */
object WallClock {
    /**
     * The first moment the clock in [calendar]'s zone reads [time]: in a repeated hour, the earlier; in a time the
     * clocks skip, the moment they jump (Athens' 03:30 on 30 March 2025 is 04:00), never `ZonedDateTime.of`'s shift by
     * the gap's length (04:30).
     */
    fun instant(
        of: LocalDateTime,
        calendar: UserCalendar,
    ): Instant {
        val transition = calendar.timeZone.rules.getTransition(of)
        // In an overlap `atZone` takes the earlier offset, the first time the clock reads it.
        return if (transition != null && transition.isGap) {
            transition.instant
        } else {
            of.atZone(calendar.timeZone).toInstant()
        }
    }

    /** What the clock in [calendar]'s zone reads at [instant], to the minute, as Swift's year-to-minute components. */
    fun time(
        of: Instant,
        calendar: UserCalendar,
    ): LocalDateTime = of.atZone(calendar.timeZone).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES)
}

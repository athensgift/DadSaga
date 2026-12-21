package app.dadsaga.presentation.shared

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.UnlockRules
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The days a quest or a boss can be dated, iOS's `EntryDateWindow`, and the day its date row opens at (ADR-0147): from
 * the child's birth day (any day for a card of before the birth) to today. The row's label is the fixed "When did it
 * happen?", read where it is drawn.
 *
 * @property earliestDay the first day the row offers; `null` for a card of before the birth, or a child with no row,
 *   which have no bound.
 * @property latestDay today, or the entry's own day when that is later.
 */
data class EntryDateWindow(
    val earliestDay: LocalDate?,
    val latestDay: LocalDate,
) {
    /**
     * The instant to record for [day]: that day at [timeOf]'s time of day in [zone] (a clock change's gap moves it
     * forward), never after [now], so today never gives a future time.
     */
    fun instant(
        day: LocalDate,
        timeOf: Instant,
        now: Instant,
        zone: ZoneId,
    ): Instant {
        val time = timeOf.atZone(zone).toLocalTime()
        val chosen = ZonedDateTime.ofLocal(day.atTime(time), zone, null).toInstant()
        return minOf(chosen, now)
    }

    companion object {
        private fun CalendarDay.date(zone: ZoneId): LocalDate = start(zone).atZone(zone).toLocalDate()

        /**
         * The days an entry of [child] can be dated, today ([now]) the last: from the birth day for a card of after the
         * birth, any day for one of before it (`UnlockRules`). An entry already dated ([current]) keeps its own day in
         * the window, so correcting its note never has to move it.
         */
        fun of(
            beforeBirth: Boolean,
            child: Child?,
            now: Instant,
            zone: ZoneId,
            current: Instant? = null,
        ): EntryDateWindow {
            val today = CalendarDay.of(now, zone).date(zone)
            val currentDay = current?.let { CalendarDay.of(it, zone).date(zone) }
            val birthDay =
                child?.let { UnlockRules.earliestDay(beforeBirth, it, CalendarDay.of(now, zone))?.date(zone) }
            return EntryDateWindow(
                earliestDay = birthDay?.let { if (currentDay != null && currentDay < it) currentDay else it },
                latestDay = if (currentDay != null && currentDay > today) currentDay else today,
            )
        }
    }
}

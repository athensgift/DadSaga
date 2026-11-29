package app.dadsaga.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.Year
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * A day on the Gregorian calendar, with no time and no time zone: a birth day is the day the dad picked, wherever the
 * phone is later (ADR-0048 §2).
 *
 * Ages and periods are counted on the Gregorian calendar whatever calendar the phone uses, so a child's worlds open at
 * the same age everywhere. Built on `java.time`, which is proleptic: before 15 October 1582 the Swift core's
 * Foundation is Julian when it goes through a time zone, so the two agree from 1583 (contract/README.md). A year is
 * one `java.time` holds, far past any birth day.
 */
@ConsistentCopyVisibility
data class CalendarDay private constructor(
    val year: Int,
    val month: Int,
    val day: Int,
) : Comparable<CalendarDay> {
    /**
     * The first moment of the day in [zone]. A day whose midnight a clock change skips starts at the first moment that
     * exists. Found from noon, as the Swift core does: a day a zone skipped starts on the day after.
     */
    fun start(zone: ZoneId): Instant =
        ZonedDateTime
            .of(localDate().atTime(LocalTime.NOON), zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()

    /**
     * The day [months] months later, on the same day of the month or the month's last day if it is shorter: a child
     * born on 31 January turns one month on 28 or 29 February. Floor division, so a month before year 0 is right.
     */
    fun addingMonths(months: Int): CalendarDay {
        // In Long, as Swift's Int is 64-bit: twelve times a large year doesn't fit in an Int.
        val index = year.toLong() * MONTHS_IN_YEAR + (month - 1) + months
        val year = Math.toIntExact(Math.floorDiv(index, MONTHS_IN_YEAR.toLong()))
        val month = Math.floorMod(index, MONTHS_IN_YEAR.toLong()).toInt() + 1
        return CalendarDay(year, month, minOf(day, length(month, year)))
    }

    /** The day [days] days later. */
    fun addingDays(days: Int): CalendarDay = of(localDate().plusDays(days.toLong()))

    /**
     * Days from this day to [later]: negative when [later] is earlier. Counted on the calendar, so no time zone's clock
     * change or skipped day is in it.
     */
    fun daysUntil(later: CalendarDay): Int = Math.toIntExact(later.localDate().toEpochDay() - localDate().toEpochDay())

    /** Completed months from this day to [later]. Never negative. A month is complete on its clamped day too. */
    fun monthsUntil(later: CalendarDay): Int {
        val months = (later.year - year) * MONTHS_IN_YEAR + (later.month - month)
        val completed = if (addingMonths(months) > later) months - 1 else months
        return maxOf(0, completed)
    }

    override fun compareTo(other: CalendarDay): Int =
        compareValuesBy(this, other, { it.year }, { it.month }, { it.day })

    private fun localDate(): LocalDate = LocalDate.of(year, month, day)

    companion object {
        private const val MONTHS_IN_YEAR = 12

        /** `null` for a day the Gregorian calendar doesn't have, such as 30 February. */
        fun of(
            year: Int,
            month: Int,
            day: Int,
        ): CalendarDay? =
            if (year in Year.MIN_VALUE..Year.MAX_VALUE && month in 1..MONTHS_IN_YEAR && day in 1..length(month, year)) {
                CalendarDay(year, month, day)
            } else {
                null
            }

        /** The day [instant] falls on in [zone]. */
        fun of(
            instant: Instant,
            zone: ZoneId,
        ): CalendarDay = of(instant.atZone(zone).toLocalDate())

        private fun of(date: LocalDate): CalendarDay = CalendarDay(date.year, date.monthValue, date.dayOfMonth)

        private fun length(
            month: Int,
            year: Int,
        ): Int = Month.of(month).length(Year.isLeap(year.toLong()))
    }
}

package app.dadsaga.domain

import java.time.DayOfWeek

/**
 * Weekdays as the Swift core numbers them, 1 = Sunday to 7 = Saturday (ADR-0084 §7), against `java.time`'s
 * [DayOfWeek], which starts on Monday. The one place the two are mapped.
 */
object Weekday {
    private const val DAYS_IN_WEEK = 7

    /** The weekday numbered [weekday], 1 = Sunday. */
    fun dayOfWeek(weekday: Int): DayOfWeek {
        require(weekday in 1..DAYS_IN_WEEK) { "A weekday is 1 (Sunday) to 7 (Saturday), not $weekday." }
        return DayOfWeek.SUNDAY.plus((weekday - 1).toLong())
    }

    /** The number of [day], 1 = Sunday. */
    fun number(day: DayOfWeek): Int = day.value % DAYS_IN_WEEK + 1
}

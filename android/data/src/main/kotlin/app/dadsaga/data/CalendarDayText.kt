package app.dadsaga.data

import app.dadsaga.domain.CalendarDay
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** `yyyy-MM-dd` on the Gregorian calendar: how the store and the copy write a birth day. */
internal fun calendarDayText(day: CalendarDay): String = LocalDate.of(day.year, day.month, day.day).toString()

/** ISO's strict reading, so `2024-02-30` is no day. */
internal fun readCalendarDay(text: String): CalendarDay? =
    try {
        val date = LocalDate.parse(text)
        CalendarDay.of(date.year, date.monthValue, date.dayOfMonth)
    } catch (_: DateTimeParseException) {
        null
    }

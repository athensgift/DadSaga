package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Instant
import java.time.ZoneId

/** The Swift core's `CalendarDayTests`, by the same names. `contract/rules/calendar-day.json` pins the traps. */
class CalendarDayTests {
    @Test
    fun `given days the Gregorian calendar doesn't have, when making them, then they are rejected`() {
        assertNull(CalendarDay.of(2025, 2, 30))
        assertNull(CalendarDay.of(2025, 2, 29))
        assertNull(CalendarDay.of(2025, 13, 1))
        assertNotNull(CalendarDay.of(2024, 2, 29))
        assertNotNull(CalendarDay.of(2000, 2, 29))
        assertNull(CalendarDay.of(1900, 2, 29))
    }

    @Test
    fun `given one moment, when reading its day in Auckland and in Los Angeles, then the days differ`() {
        val moment = Instant.ofEpochSecond(1_741_951_800) // 15 March 2025, 00:30 in Auckland.

        assertEquals(day(2025, 3, 15), CalendarDay.of(moment, ZoneId.of("Pacific/Auckland")))
        assertEquals(day(2025, 3, 14), CalendarDay.of(moment, ZoneId.of("America/Los_Angeles")))
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(
        "Europe/Athens, 2026-03-29",
        "America/Santiago, 2026-09-06",
        "America/Sao_Paulo, 2018-11-04",
        "Pacific/Auckland, 2025-03-15",
        "UTC, 2024-02-29",
    )
    fun `given a day and a zone, when finding its start, then it falls on that day, even where midnight is skipped`(
        identifier: String,
        text: String,
    ) {
        val zone = ZoneId.of(identifier)
        val (year, month, date) = text.split("-").map(String::toInt)
        val day = day(year, month, date)
        val start = day.start(zone)

        assertEquals(day, CalendarDay.of(start, zone))
        assertEquals(day.addingDays(-1), CalendarDay.of(start.minusSeconds(1), zone))
    }

    @Test
    fun `given a day late in a month, when adding months, then a shorter month ends on its last day`() {
        assertEquals(day(2025, 2, 28), day(2025, 1, 31).addingMonths(1))
        assertEquals(day(2024, 2, 29), day(2024, 1, 31).addingMonths(1))
        assertEquals(day(2025, 2, 28), day(2024, 2, 29).addingMonths(12))
        assertEquals(day(2028, 2, 29), day(2024, 2, 29).addingMonths(48))
        assertEquals(day(2026, 1, 15), day(2024, 11, 15).addingMonths(14))
    }

    @Test
    fun `given two days, when counting completed months, then a month is complete on the day it is reached`() {
        val birth = day(2025, 1, 31)
        assertEquals(0, birth.monthsUntil(day(2025, 2, 27)))
        assertEquals(1, birth.monthsUntil(day(2025, 2, 28)))
        assertEquals(1, birth.monthsUntil(day(2025, 3, 30)))
        assertEquals(2, birth.monthsUntil(day(2025, 3, 31)))
        assertEquals(0, birth.monthsUntil(day(2024, 12, 1)))
        assertEquals(0, birth.monthsUntil(birth))
    }

    @Test
    fun `given days across a year's end and a leap day, when adding days, then the calendar is followed`() {
        assertEquals(day(2025, 1, 1), day(2024, 12, 31).addingDays(1))
        assertEquals(day(2024, 2, 29), day(2024, 2, 28).addingDays(1))
        assertEquals(day(2025, 2, 28), day(2025, 3, 1).addingDays(-1))
    }

    @Test
    fun `given a month before year 0, when adding months, then the division rounds down`() {
        assertEquals(CalendarDay.of(-1, 12, 15), day(0, 1, 15).addingMonths(-1))
        assertEquals(CalendarDay.of(-2, 12, 31), day(0, 1, 31).addingMonths(-13))
    }
}

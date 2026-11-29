package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The Swift core's `WeeklyQuestTests`, so far its weeks half (`sundayNight`, and `sameInEveryTimeZone`'s week
 * numbers), and the weekday numbering. The pick's tests join it with 1.3b.
 */
class WeeklyQuestTests {
    private val utcMonday = UserCalendar(ZoneOffset.UTC, DayOfWeek.MONDAY)

    private fun utc(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Instant = day(year, month, day).start(ZoneOffset.UTC).plusSeconds(hour * 3_600L + minute * 60L)

    @Test
    fun `given Sunday just before midnight, when finding its week, then it belongs to the week that began on Monday`() {
        val week = WeeklyQuest.week(utc(2026, 11, 22, 23, 59), utcMonday)

        assertEquals(utc(2026, 11, 16, 0, 0), week.start)
        assertEquals(utc(2026, 11, 23, 0, 0), week.end)
    }

    @ParameterizedTest(name = "{0}, first weekday {1}")
    @CsvSource(
        "Pacific/Kiritimati, 1",
        "Pacific/Kiritimati, 2",
        "Pacific/Kiritimati, 7",
        "Pacific/Pago_Pago, 1",
        "Pacific/Pago_Pago, 2",
        "Pacific/Pago_Pago, 7",
        "America/Santiago, 2",
        "Europe/Athens, 2",
        "Australia/Lord_Howe, 1",
    )
    fun `given the dad travels, when numbering the weeks for two years, then every week keeps its number`(
        identifier: String,
        firstWeekday: Int,
    ) {
        val here = UserCalendar(ZoneOffset.UTC, Weekday.dayOfWeek(firstWeekday))
        val there = here.copy(timeZone = ZoneId.of(identifier))
        val first = day(2026, 11, 18)

        // Two years of Wednesdays at noon, so every clock change is crossed.
        for (offset in 0 until 110) {
            val wednesday = first.addingDays(7 * offset)
            val noon = { calendar: UserCalendar -> wednesday.start(calendar.timeZone).plusSeconds(12 * 3_600L) }
            val home = WeeklyQuest.week(noon(here), here)
            val away = WeeklyQuest.week(noon(there), there)

            assertEquals(
                WeeklyQuest.weekNumber(home, here),
                WeeklyQuest.weekNumber(away, there),
                "the week of $wednesday",
            )
        }
    }

    @Test
    fun `given the Swift core's weekday numbers, when mapping them, then 1 is Sunday and 7 is Saturday, both ways`() {
        assertEquals(DayOfWeek.SUNDAY, Weekday.dayOfWeek(1))
        assertEquals(DayOfWeek.MONDAY, Weekday.dayOfWeek(2))
        assertEquals(DayOfWeek.SATURDAY, Weekday.dayOfWeek(7))
        assertEquals((1..7).toList(), (1..7).map { Weekday.number(Weekday.dayOfWeek(it)) })
    }

    @Test
    fun `given a number outside 1 to 7, when mapping it, then it is refused`() {
        assertThrows(IllegalArgumentException::class.java) { Weekday.dayOfWeek(0) }
        assertThrows(IllegalArgumentException::class.java) { Weekday.dayOfWeek(8) }
    }
}

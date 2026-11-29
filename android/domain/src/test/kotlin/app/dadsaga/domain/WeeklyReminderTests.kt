package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** The Swift core's `WeeklyReminderTests`, and the weekday numbering the port could get wrong. */
class WeeklyReminderTests {
    private fun calendar(zone: String = "UTC") = UserCalendar(ZoneId.of(zone), DayOfWeek.MONDAY)

    private fun date(
        month: Int,
        day: Int,
        hour: Int,
        minute: Int = 0,
        zone: String = "UTC",
    ): Instant = LocalDateTime.of(2026, month, day, hour, minute).atZone(ZoneId.of(zone)).toInstant()

    @Test
    fun `given the default on a Wednesday, when asking for the next date, then it is Saturday at 10_00`() {
        assertEquals(listOf(date(11, 21, 10)), WeeklyReminder.DEFAULT.nextDates(date(11, 18, 12), 1, calendar()))
    }

    @Test
    fun `given Saturday at exactly 10_00, when asking for the next date, then it is the following Saturday`() {
        assertEquals(listOf(date(11, 28, 10)), WeeklyReminder.DEFAULT.nextDates(date(11, 21, 10), 1, calendar()))
    }

    @Test
    fun `given Sunday 18_30, when asking from Sunday morning, then it is that same evening`() {
        val reminder = WeeklyReminder.of(isEnabled = true, weekday = 1, hour = 18, minute = 30, wasOffered = true)
        assertEquals(listOf(date(11, 22, 18, 30)), reminder.nextDates(date(11, 22, 9), 1, calendar()))
    }

    @Test
    fun `given Athens time, when four dates cross the end of summer time, then each stays at 10_00 local`() {
        val athens = "Europe/Athens"
        val dates = WeeklyReminder.DEFAULT.nextDates(date(10, 14, 12, zone = athens), 4, calendar(athens))
        assertEquals(
            listOf(17, 24, 31).map { date(10, it, 10, zone = athens) } + date(11, 7, 10, zone = athens),
            dates,
        )
    }

    @Test
    fun `given Sunday 02_00 at Lord Howe, when the clocks skip to 02_30, then that week's note is at 02_30`() {
        val lordHowe = calendar("Australia/Lord_Howe")
        val reminder = WeeklyReminder.of(isEnabled = true, weekday = 1, hour = 2, minute = 0, wasOffered = true)
        val dates = reminder.nextDates(Instant.parse("2025-09-27T00:00:00Z"), 4, lordHowe)
        val local = dates.map { LocalDateTime.ofInstant(it, lordHowe.timeZone) }
        assertEquals(
            listOf("2025-09-28T02:00", "2025-10-05T02:30", "2025-10-12T02:00", "2025-10-19T02:00"),
            local.map { it.toString() },
        )
    }

    @Test
    fun `given Sunday 01_30 in New York, when asked between its two 01_30s, then the next is a week on`() {
        val reminder = WeeklyReminder.of(isEnabled = true, weekday = 1, hour = 1, minute = 30, wasOffered = true)
        val dates = reminder.nextDates(Instant.parse("2025-11-02T06:00:00Z"), 1, calendar("America/New_York"))
        assertEquals(listOf(Instant.parse("2025-11-09T06:30:00Z")), dates)
    }

    @Test
    fun `given Saturday 23_30 in Nuuk, when the clocks skip that hour, then the note is Sunday's first moment`() {
        val reminder = WeeklyReminder.of(isEnabled = true, weekday = 7, hour = 23, minute = 30, wasOffered = true)
        val dates = reminder.nextDates(Instant.parse("2025-03-20T12:00:00Z"), 3, calendar("America/Nuuk"))
        assertEquals(
            listOf("2025-03-23T01:30:00Z", "2025-03-30T01:00:00Z", "2025-04-06T00:30:00Z").map(Instant::parse),
            dates,
        )
    }

    @Test
    fun `given out-of-range values, when creating or changing, then they are clamped to a real day and time`() {
        val made = WeeklyReminder.of(isEnabled = true, weekday = 9, hour = 25, minute = -3, wasOffered = false)
        assertEquals(listOf(7, 23, 0), listOf(made.weekday, made.hour, made.minute))
        val changed = WeeklyReminder.DEFAULT.changed(weekday = 0, hour = -1, minute = 60)
        assertEquals(listOf(1, 0, 59), listOf(changed.weekday, changed.hour, changed.minute))
    }

    /**
     * Kotlin only: Swift numbers weekdays from Sunday and `DayOfWeek` from Monday, so a port that mixes them puts
     * every note a day off.
     */
    @Test
    fun `given each weekday from a Wednesday, when asking for the next date, then it falls on that weekday`() {
        val wednesday = Instant.parse("2025-06-11T12:00:00Z")
        val expected = listOf("SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY")
        val days =
            (1..7).map { weekday ->
                val reminder = WeeklyReminder.of(true, weekday, hour = 18, minute = 0, wasOffered = true)
                LocalDateTime
                    .ofInstant(
                        reminder.nextDates(wednesday, 1, calendar()).single(),
                        ZoneId.of("UTC"),
                    ).dayOfWeek
            }
        assertEquals(expected, days.map { it.name })
    }
}

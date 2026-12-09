package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Kotlin only (ADR-0111 §12): a note time read back as a moment, "due by the clock on the wall" (ADR-0072 §3). */
class WallClockTests {
    private fun calendar(zone: String) = UserCalendar(ZoneId.of(zone), DayOfWeek.MONDAY)

    @Test
    fun `given a plain time in Athens, when reading it as a moment, then it is that time at Athens' offset`() {
        val time = LocalDateTime.of(2026, 11, 21, 10, 0)

        val instant = WallClock.instant(time, calendar("Europe/Athens"))

        assertEquals(Instant.parse("2026-11-21T08:00:00Z"), instant)
    }

    @Test
    fun `given a time the clocks skip, when reading it as a moment, then it is the moment they jump`() {
        // Athens went from 03:00 to 04:00 on 29 March 2026, at 01:00 UTC.
        val time = LocalDateTime.of(2026, 3, 29, 3, 30)

        val instant = WallClock.instant(time, calendar("Europe/Athens"))

        assertEquals(Instant.parse("2026-03-29T01:00:00Z"), instant)
        assertEquals(LocalDateTime.of(2026, 3, 29, 4, 0), WallClock.time(instant, calendar("Europe/Athens")))
    }

    @Test
    fun `given a saved time the clocks skip, when reading it back, then it is shifted later by the gap, as Swift's`() {
        // Athens skipped 03:00 to 04:00 on 29 March 2026: Swift's `Calendar.date(from:)` reads 03:30 as 04:30.
        val time = LocalDateTime.of(2026, 3, 29, 3, 30)

        assertEquals(Instant.parse("2026-03-29T01:30:00Z"), WallClock.readBack(time, calendar("Europe/Athens")))
    }

    @Test
    fun `given a plain saved time, when reading it back, then it is the moment a note is due at`() {
        val time = LocalDateTime.of(2026, 11, 21, 10, 0)

        assertEquals(
            WallClock.instant(time, calendar("Europe/Athens")),
            WallClock.readBack(time, calendar("Europe/Athens")),
        )
    }

    @Test
    fun `given a time the clocks read twice, when reading it as a moment, then it is the first reading`() {
        // Athens went from 04:00 back to 03:00 on 25 October 2026: 03:30 is read at 00:30 and at 01:30 UTC.
        val time = LocalDateTime.of(2026, 10, 25, 3, 30)

        assertEquals(Instant.parse("2026-10-25T00:30:00Z"), WallClock.instant(time, calendar("Europe/Athens")))
    }

    @Test
    fun `given Lord Howe's half-hour jump, when reading a skipped time, then it is the moment the clocks jump`() {
        // Lord Howe went from 02:00 to 02:30 on 4 October 2026, at 15:30 UTC the day before.
        val time = LocalDateTime.of(2026, 10, 4, 2, 15)

        val instant = WallClock.instant(time, calendar("Australia/Lord_Howe"))

        assertEquals(Instant.parse("2026-10-03T15:30:00Z"), instant)
        assertEquals(LocalDateTime.of(2026, 10, 4, 2, 30), WallClock.time(instant, calendar("Australia/Lord_Howe")))
    }

    @Test
    fun `given a moment with seconds, when reading the clock, then it reads to the minute`() {
        val time = WallClock.time(Instant.parse("2026-11-21T10:00:59Z"), calendar("UTC"))

        assertEquals(LocalDateTime.of(2026, 11, 21, 10, 0), time)
    }
}

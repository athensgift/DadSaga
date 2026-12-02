package app.dadsaga.presentation.home

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Home's midnight read waits until the next day has begun in the phone's zone (ADR-0098 §3). */
class NextDayTests {
    @Test
    fun `given an ordinary evening, when waiting for the next day, then it is the time to midnight and a second`() {
        val now = Instant.parse("2026-03-04T22:30:00Z")

        assertEquals(Duration.ofMinutes(90).plusSeconds(1), untilNextDay(now, ZoneOffset.UTC))
    }

    @Test
    fun `given a next day that starts after a DST gap, when waiting for it, then it is the time to its first moment`() {
        // Santiago moved its clocks from 00:00 to 01:00 on 8 September 2024: that day began at 01:00, -03:00.
        val santiago = ZoneId.of("America/Santiago")
        val now = Instant.parse("2024-09-08T03:00:00Z") // 23:00 on the 7th, -04:00

        assertEquals(Duration.ofHours(1).plusSeconds(1), untilNextDay(now, santiago))
    }
}

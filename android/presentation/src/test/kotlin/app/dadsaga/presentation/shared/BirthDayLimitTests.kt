package app.dadsaga.presentation.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** The date dialog's limits (ADR-0097 §7, §13): up to today, read at the dialog's UTC midnights, in today's years. */
class BirthDayLimitTests {
    private val today = LocalDate.of(2026, 12, 2)
    private val sut = BirthDayLimit(today)

    private fun LocalDate.utcMidnight(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `given today, when asked, then it can be chosen`() {
        assertTrue(sut.isSelectableDate(today.utcMidnight()))
        assertTrue(sut.isSelectableDate(today.minusYears(3).utcMidnight()))
    }

    @Test
    fun `given tomorrow, when asked, then it can't be chosen`() {
        assertFalse(sut.isSelectableDate(today.plusDays(1).utcMidnight()))
    }

    @Test
    fun `given the last millisecond of today in UTC, when asked, then it is still today`() {
        assertTrue(sut.isSelectableDate(today.plusDays(1).utcMidnight() - 1))
    }

    @Test
    fun `given the years, when asked, then they end at today's`() {
        assertTrue(sut.isSelectableYear(2026))
        assertFalse(sut.isSelectableYear(2027))
        assertEquals(FIRST_BIRTH_YEAR..2026, birthYears(today))
    }

    @Test
    fun `given a UTC midnight, when read as a day, then it is that day`() {
        assertEquals(today, utcDay(today.utcMidnight()))
    }
}

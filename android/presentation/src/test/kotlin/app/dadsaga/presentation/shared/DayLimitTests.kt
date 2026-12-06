package app.dadsaga.presentation.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The date dialog's limits (ADR-0097 §7, §13, ADR-0104 §2): from a first's earliest day if it has one, up to today,
 * read at the dialog's UTC midnights, in those days' years.
 */
class DayLimitTests {
    private val today = LocalDate.of(2026, 12, 2)
    private val sut = DayLimit(null, today)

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
        assertEquals(FIRST_BIRTH_YEAR..2026, dayYears(null, today))
    }

    @Test
    fun `given a UTC midnight, when read as a day, then it is that day`() {
        assertEquals(today, utcDay(today.utcMidnight()))
    }

    @Test
    fun `given an earliest day, when asked, then it and the days after can be chosen, not the day before`() {
        val earliest = LocalDate.of(2025, 3, 10)
        val bounded = DayLimit(earliest, today)
        assertTrue(bounded.isSelectableDate(earliest.utcMidnight()))
        assertTrue(bounded.isSelectableDate(today.utcMidnight()))
        assertFalse(bounded.isSelectableDate(earliest.minusDays(1).utcMidnight()))
        assertFalse(bounded.isSelectableDate(today.plusDays(1).utcMidnight()))
    }

    @Test
    fun `given an earliest day, when the years are asked, then they start at its year`() {
        val bounded = DayLimit(LocalDate.of(2025, 3, 10), today)
        assertFalse(bounded.isSelectableYear(2024))
        assertTrue(bounded.isSelectableYear(2025))
        assertEquals(2025..2026, dayYears(LocalDate.of(2025, 3, 10), today))
    }

    @Test
    fun `given an earliest day before 1900, when the years are asked, then they start at 1900`() {
        assertEquals(FIRST_BIRTH_YEAR..2026, dayYears(LocalDate.of(FIRST_BIRTH_YEAR - 5, 1, 1), today))
    }

    @Test
    fun `given a shown day before the first birth year, when the years are asked, then they start at its year`() {
        val old = LocalDate.of(FIRST_BIRTH_YEAR - 1, 6, 1)
        assertEquals(FIRST_BIRTH_YEAR - 1..2026, dayYears(LocalDate.of(1, 1, 1), today, old))
        assertTrue(DayLimit(LocalDate.of(1, 1, 1), today, old).isSelectableYear(FIRST_BIRTH_YEAR - 1))
        assertEquals(2025..2026, dayYears(LocalDate.of(2025, 3, 10), today, LocalDate.of(2025, 3, 10)))
    }
}

package app.dadsaga.data.reminder

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.ZoneId

/** Kotlin only (ADR-0111 §12): ICU's first day of the week, 1 = Sunday, as `java.time`'s day. */
class SystemUserCalendarTests {
    private val athens = ZoneId.of("Europe/Athens")

    @Test
    fun `given ICU's numbers, when mapping, then Sunday is 1, Monday 2 and Saturday 7`() {
        assertEquals(DayOfWeek.SUNDAY, SystemUserCalendar.of(athens, 1).firstWeekday)
        assertEquals(DayOfWeek.MONDAY, SystemUserCalendar.of(athens, 2).firstWeekday)
        assertEquals(DayOfWeek.SATURDAY, SystemUserCalendar.of(athens, 7).firstWeekday)
        assertEquals(athens, SystemUserCalendar.of(athens, 2).timeZone)
    }
}

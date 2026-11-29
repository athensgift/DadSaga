package app.dadsaga.application

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.FamilyFacts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** The Swift core's `AdventureTests` (in `UseCaseTests.swift`). */
class AdventureTests {
    private val everyone = FamilyFacts(hasPartner = true, hasOlderSibling = true, hasYoungerSibling = true)

    @Test
    fun `Given a 10-month-old, when building the adventure, then the second world is current and has no bosses yet`() {
        val adventure =
            Adventure.of(Child(name = "Νίκος", birthDay = day(2026, 1, 1)), everyone, Stub.catalog, day(2026, 11, 1))

        assertEquals(ChildAge.Months(10), adventure.age)
        assertFalse(adventure.isBeyondContent)
        assertEquals("w2", adventure.currentWorld?.id)
        assertEquals(listOf("w1", "w2"), adventure.reachedWorlds.map { it.id })
    }

    @Test
    fun `Given a child not born yet and no world before birth, when building the adventure, then no world fits`() {
        val adventure =
            Adventure.of(
                Child(name = "Μπέμπης", birthDay = null),
                everyone,
                Stub.catalog,
                day(2026, 11, 21),
            )

        assertEquals(ChildAge.BeforeBirth, adventure.age)
        assertTrue(adventure.isBeyondContent)
        assertNull(adventure.currentWorld)
        assertTrue(adventure.reachedWorlds.isEmpty())
    }

    @Test
    fun `Given a child older than every world, when building the adventure, then nothing is offered`() {
        val today = Instant.ofEpochSecond(1_000_000_000)
        val born = CalendarDay.of(today.minus(Duration.ofDays(5L * 365)), ZoneOffset.UTC)

        val adventure =
            Adventure.of(
                Child(name = "Άννα", birthDay = born),
                everyone,
                Stub.catalog,
                CalendarDay.of(today, ZoneOffset.UTC),
            )

        assertTrue(adventure.isBeyondContent)
        assertNull(adventure.currentWorld)
        assertEquals(listOf("w1", "w2"), adventure.reachedWorlds.map { it.id })
    }
}

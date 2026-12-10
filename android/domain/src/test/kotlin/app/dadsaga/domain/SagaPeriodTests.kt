package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * The Swift core's `SagaPeriodTests`. `yearsStartAtMidnight` isn't here: its birth date entered in the afternoon can't
 * be written in Kotlin, whose fixture takes a day.
 */
class SagaPeriodTests {
    private val saga = SagaFixtures()

    @Test
    fun `given the second year, when asking its interval, then it runs from the first birthday to the second`() {
        assertEquals(DateInterval(saga.date(12), saga.date(24)), saga.interval(SagaPeriod.Year(2)))
    }

    @Test
    fun `given a world, when asking its interval, then it runs from its minimum age to the month after its maximum`() {
        assertEquals(DateInterval(saga.date(9), saga.date(24)), saga.interval(SagaPeriod.World("w2")))
    }

    @Test
    fun `given a year below one, a year not started, or an unknown world, when asking, then there is no interval`() {
        assertNull(saga.interval(SagaPeriod.Year(0)))
        assertNull(saga.interval(SagaPeriod.Year(3), now = saga.date(20)))
        assertNull(saga.interval(SagaPeriod.World("gone")))
    }

    @Test
    fun `given a 26-month-old with entries in each stretch, when listing, then the years, worlds and everything`() {
        val events = listOf(3, 14, 25).map { saga.quest(months = it) }

        assertEquals(
            listOf(1, 2, 3).map(SagaPeriod::Year) +
                listOf("w1", "w2", "w3").map(SagaPeriod::World) +
                SagaPeriod.Everything,
            saga.available(events, saga.date(26)),
        )
    }

    @Test
    fun `given entries in the first months and another child's later, when listing, then empty ones are left out`() {
        val events = listOf(saga.quest(months = 3), saga.quest(months = 14, child = saga.sibling))

        assertEquals(firstStretches, saga.available(events, saga.date(26)))
    }

    @Test
    fun `given a world with no end or with its ages reversed, when asking, then it runs on, or there is none`() {
        val odd =
            SagaFixtures(
                worlds =
                    listOf(
                        SagaFixtures.world("open", 1, WorldSpan.Months(0, null)),
                        SagaFixtures.world("broken", 2, WorldSpan.Months(10, 4)),
                    ),
            )

        assertEquals(DateInterval.DISTANT_FUTURE, odd.interval(SagaPeriod.World("open"), odd.date(20))?.end)
        assertNull(odd.interval(SagaPeriod.World("broken"), odd.date(20)))
    }

    @Test
    fun `given a newborn with a first entry, when listing, then the first year, the first world, and everything`() {
        val events = listOf(saga.quest(months = 0, days = 1))

        assertEquals(firstStretches, saga.available(events, saga.date(0, days = 3)))
    }

    @Test
    fun `given no entries yet, when listing periods, then only everything`() {
        assertEquals(listOf(SagaPeriod.Everything), saga.available(emptyList(), saga.date(26)))
    }

    private val firstStretches = listOf(SagaPeriod.Year(1), SagaPeriod.World("w1"), SagaPeriod.Everything)
}

package app.dadsaga.domain

import app.dadsaga.domain.SagaOccasion.Kind.Birthday
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * The Swift core's `SagaOccasionTests`. `birthdayFromMidnight`'s birth date entered in the afternoon can't be written
 * in Kotlin, whose fixture takes a day: the hours around midnight are asked all the same.
 */
class SagaOccasionTests {
    private val saga = SagaFixtures()

    @Test
    fun `given an entry in the second year, when the second birthday comes, then it shows for 30 days, never before`() {
        val events = listOf(saga.quest(months = 18))

        assertNull(saga.occasion(events, months = 24, days = -1))
        assertEquals(Birthday(2), saga.occasion(events, months = 24)?.kind)
        assertEquals(SagaPeriod.Year(2), saga.occasion(events, months = 24, days = 29)?.period)
        assertNull(saga.occasion(events, months = 24, days = 30))
    }

    @Test
    fun `given a child born on 29 February, when they turn one, then the birthday shows on 28 February`() {
        val leap = SagaFixtures(birthDay = day(2024, 2, 29))
        val events = listOf(leap.quest(months = 6))
        val feb28 = day(2025, 2, 28).start(leap.zone)

        assertEquals(Birthday(1), SagaOccasions.latest(leap.child, events, leap.catalog, feb28, leap.zone)?.kind)
    }

    @Test
    fun `given an entry in the first world, when the child turns 9 months, then it offers the world they left`() {
        val events = listOf(saga.event(ProgressEvent.Kind.First("f1"), months = 3))

        assertNull(saga.occasion(events, months = 9, days = -1))
        val occasion = saga.occasion(events, months = 9)
        assertEquals(saga.leaving("w1"), occasion?.kind)
        assertEquals(SagaPeriod.World("w1"), occasion?.period)
    }

    @Test
    fun `given entries in the second year, when the birthday is also the day World 2 ends, then the birthday wins`() {
        val events = listOf(saga.quest(months = 10), saga.quest(months = 20))

        assertEquals(Birthday(2), saga.occasion(events, months = 24)?.kind)
        assertEquals(SagaPeriod.Year(2), saga.occasion(events, months = 24, days = 29)?.period)
    }

    @Test
    fun `given entries in World 2 but none in the second year, when the child turns two, then the world is offered`() {
        assertEquals(saga.leaving("w2"), saga.occasion(listOf(saga.quest(months = 10)), months = 24)?.kind)
    }

    @Test
    fun `given an entry in the last world but none in the sixth year, when they grow past it, then it is offered`() {
        assertEquals(saga.leaving("w4"), saga.occasion(listOf(saga.quest(months = 50)), months = 72, days = 1)?.kind)
    }

    @Test
    fun `given an entry in the sixth year, when the birthday is also the last world's end, then the birthday wins`() {
        val events = listOf(saga.quest(months = 66), saga.quest(months = 50))

        assertEquals(Birthday(6), saga.occasion(events, months = 72)?.kind)
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 2, 3, 4, 5, 6, 7])
    fun `given an entry every month and each offer answered, when a birthday comes, then its film is offered`(
        years: Int,
    ) {
        val events = (0..<12 * years).map { saga.quest(months = it, days = 1) }
        val answered = mutableSetOf<String>()
        // A look every month up to the birthday, answering whatever is offered, as a dad who opens the app would.
        for (month in 0..<12 * years) {
            saga.occasion(events, months = month, answered = answered)?.let { answered += it.id }
        }

        assertEquals(Birthday(years), saga.occasion(events, months = 12 * years, answered = answered)?.kind)
    }

    @Test
    fun `given a child past the last world, when they turn seven, then the birthday is still offered`() {
        assertEquals(Birthday(7), saga.occasion(listOf(saga.quest(months = 80)), months = 84)?.kind)
    }

    @Test
    fun `given a birthday, when its morning comes, then the offer shows, and not the hour before midnight`() {
        val events = listOf(saga.quest(months = 18))

        assertEquals(Birthday(2), saga.occasion(events, months = 24, hours = 8)?.kind)
        assertNull(saga.occasion(events, months = 24, hours = -1))
    }

    @Test
    fun `given the birthday answered, when the world that ended the same day still shows, then nothing is offered`() {
        val events = listOf(saga.quest(months = 20))
        val birthday = checkNotNull(saga.occasion(events, months = 24, days = 1))

        assertNull(saga.occasion(events, months = 24, days = 1, answered = setOf(birthday.id)))
    }

    @Test
    fun `given a world with no end, when the child is in it, then it is never offered as left`() {
        val open = SagaFixtures(worlds = listOf(SagaFixtures.world("w1", 1, WorldSpan.Months(0, null))))
        val events = listOf(open.quest(months = 3))

        assertNull(open.occasion(events, months = 9))
        assertEquals(Birthday(1), open.occasion(events, months = 12)?.kind)
    }

    @Test
    fun `given no entry of this child in the period, when the day comes, then nothing is offered`() {
        assertNull(saga.occasion(emptyList(), months = 24))
        assertNull(saga.occasion(listOf(saga.quest(months = 18, child = saga.sibling)), months = 24))
        assertNull(saga.occasion(listOf(saga.quest(months = 6)), months = 24))
    }

    @Test
    fun `given two occasions, when comparing ids, then each is stable and its own`() {
        val events = listOf(saga.quest(months = 5), saga.quest(months = 20))
        val birthday = checkNotNull(saga.occasion(events, months = 24))
        val world = checkNotNull(saga.occasion(events, months = 9, days = 1))

        assertEquals(birthday.id, saga.occasion(events, months = 24, days = 5)?.id)
        assertNotEquals(birthday.id, world.id)
        assertEquals(saga.child.id, birthday.childID)
    }

    // A family.

    /** Νίκος is born [days] after Άννα. */
    private fun brother(days: Int) = Child(name = "Νίκος", birthDay = saga.child.birthDay?.addingDays(days))

    private fun familyOccasion(
        children: List<Child>,
        events: List<ProgressEvent>,
        days: Int = 0,
        answered: Set<String> = emptySet(),
    ): SagaOccasion? =
        SagaOccasions.latestForFamily(children, events, saga.catalog, saga.date(24, days), saga.zone, answered)

    @Test
    fun `given Anna's birthday today and Niko's ten days ago, when home looks, then Anna's is offered`() {
        val niko = brother(days = -10)
        val events = listOf(saga.quest(months = 18), saga.quest(months = 18, child = niko))

        val occasion = familyOccasion(listOf(niko, saga.child), events)

        assertEquals(saga.child.id, occasion?.childID)
        assertEquals(Birthday(2), occasion?.kind)
    }

    @Test
    fun `given Anna's newer occasion answered, when Niko's older one still shows, then nothing is offered`() {
        val niko = brother(days = -10)
        val events = listOf(saga.quest(months = 18), saga.quest(months = 18, child = niko))
        val annas = checkNotNull(familyOccasion(listOf(niko, saga.child), events))

        assertNull(familyOccasion(listOf(niko, saga.child), events, answered = setOf(annas.id)))
    }

    @Test
    fun `given twins with a birthday today, when the first's is answered, then the second's shows, then none`() {
        val twin = saga.sibling
        val family = listOf(saga.child, twin)
        val events =
            listOf(saga.quest(months = 18), saga.event(ProgressEvent.Kind.First("f1"), months = 20, child = twin))

        val first = checkNotNull(familyOccasion(family, events, days = 3))
        assertEquals(saga.child.id, first.childID)

        val second = checkNotNull(familyOccasion(family, events, days = 3, answered = setOf(first.id)))
        assertEquals(twin.id, second.childID)
        assertEquals(Birthday(2), second.kind)

        assertNull(familyOccasion(family, events, days = 3, answered = setOf(first.id, second.id)))
    }

    @Test
    fun `given a birthday today with nothing in that year, when home looks, then a sibling's older one shows`() {
        val niko = brother(days = -10)
        val events = listOf(saga.quest(months = 18, child = niko))

        assertEquals(niko.id, familyOccasion(listOf(saga.child, niko), events)?.childID)
        assertNull(familyOccasion(listOf(saga.child), events))
        assertNull(familyOccasion(emptyList(), events))
    }
}

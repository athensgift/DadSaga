package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The Swift core's `SagaBeforeBirthTests`: World 0 in the film (ADR-0053 §2), a period that ends on the birth day and
 * its offer on that day.
 */
class SagaBeforeBirthTests {
    private val saga =
        SagaFixtures(
            worlds =
                listOf(
                    SagaFixtures.world("w0", 0, WorldSpan.BeforeBirth),
                    SagaFixtures.world("w1", 1, WorldSpan.Months(0, 8)),
                    SagaFixtures.world("w2", 2, WorldSpan.Months(9, null)),
                ),
        )
    private val birth = saga.date(0)
    private val notBorn = Child(id = saga.child.id, name = "Μπέμπης", birthDay = null)
    private val first = ProgressEvent.Kind.First("f1")

    @Test
    fun `given a born child, when reading World 0's period, then it ends on the birth day and year 1 starts there`() {
        assertEquals(birth, saga.interval(SagaPeriod.World("w0"), saga.date(3))?.end)
        assertEquals(birth, saga.interval(SagaPeriod.Year(1), saga.date(3))?.start)
    }

    @Test
    fun `given a child not born yet, when reading periods, then World 0 is open, with no year, and can be told`() {
        val now = saga.date(3)

        assertEquals(DateInterval.DISTANT_FUTURE, saga.interval(SagaPeriod.World("w0"), now, notBorn)?.end)
        assertNull(saga.interval(SagaPeriod.Year(1), now, notBorn))
        assertNull(saga.interval(SagaPeriod.World("w1"), now, notBorn))
        assertEquals(
            listOf(SagaPeriod.World("w0"), SagaPeriod.Everything),
            saga.available(listOf(saga.event(first, months = 1)), now, notBorn),
        )
    }

    @Test
    fun `given an entry before the birth, when the birth day comes, then World 0's film is offered, never before`() {
        val before = listOf(saga.event(first, months = -2))

        val offer = checkNotNull(saga.occasion(before, months = 0, hours = 10))
        assertEquals(SagaPeriod.World("w0"), offer.period)
        assertEquals(birth, offer.date)
        assertNull(saga.occasion(before, months = 0, days = -1))
        assertNull(SagaOccasions.latest(notBorn, before, saga.catalog, birth, saga.zone))
        assertNull(saga.occasion(listOf(saga.event(first, months = 1)), months = 0, hours = 10))
    }

    @Test
    fun `given entries before and after the birth, when the whole saga is cut, then the ones before get World 0's`() {
        val storyboard = saga.storyboard(listOf(saga.first(1, months = -3), saga.first(2, months = 2)))

        assertEquals(listOf("w0" to 1, "w1" to 2), storyboard.chapters)
        assertEquals(saga.date(-3), storyboard.span.start)
    }

    @Test
    fun `given a child not born yet, when their film is cut, then it is before birth, from the first entry's day`() {
        val entry = saga.first(1, months = 1, days = 3).copy(date = saga.date(1, days = 3, hours = 9))

        val storyboard = saga.storyboard(listOf(entry), now = saga.date(4), child = notBorn)

        assertEquals(ChildAge.BeforeBirth, storyboard.childAge)
        assertEquals(saga.date(1, days = 3), storyboard.span.start)
    }

    @Test
    fun `given an entry on the birth day in Athens, the day before in UTC, when read there, then it is World 1's`() {
        val athens = ZoneId.of("Europe/Athens")
        val birthDay = day(2026, 6, 10)
        val child = Child(name = "Άννα", birthDay = birthDay)
        // 00:30 on 10 June in Athens (UTC+3) is 21:30 on 9 June in UTC.
        val entry = birthDay.start(athens).plusSeconds(30 * 60)
        assertEquals(day(2026, 6, 9), CalendarDay.of(entry, ZoneOffset.UTC))
        val now = entry.plusSeconds(40 * 86_400)

        val harbour = checkNotNull(SagaPeriod.World("w0").interval(child, saga.catalog, now, athens))
        val cave = checkNotNull(SagaPeriod.World("w1").interval(child, saga.catalog, now, athens))
        assertFalse(harbour.holds(entry))
        assertTrue(cave.holds(entry))

        val events =
            listOf(
                ProgressEvent(authorID = testDad, kind = first, childID = child.id, date = entry),
                ProgressEvent(
                    authorID = testDad,
                    kind = ProgressEvent.Kind.First("f2"),
                    childID = child.id,
                    date = entry.minusSeconds(86_400),
                ),
            )
        val cast = SagaCast(testDadProfile, child)
        val film = SagaStoryboard.make(events, cast, SagaPeriod.Everything, saga.catalog, now, athens)
        assertEquals(listOf("w0" to 1, "w1" to 2), film?.chapters)
    }
}

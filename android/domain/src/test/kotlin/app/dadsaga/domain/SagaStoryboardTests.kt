package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration

/**
 * The Swift core's `SagaStoryboardTests`. `childAgeAtTheLastMomentOfTheYear` runs once: its two hours of birth are one
 * birth day.
 */
class SagaStoryboardTests {
    private val saga = SagaFixtures()

    private fun SagaStoryboard.entry(event: ProgressEvent): TimelineEntry =
        scenes.firstNotNullOf { scene -> (scene.kind as? SagaScene.Kind.Entry)?.entry?.takeIf { it.id == event.id } }

    private fun SagaStoryboard.secondsOf(events: List<ProgressEvent>): List<Double> {
        val ids = events.map { it.id }.toSet()
        return scenes.filter { (it.kind as? SagaScene.Kind.Entry)?.entry?.id in ids }.map { it.seconds }
    }

    private fun chapter(
        worldID: String,
        number: Int,
    ) = SagaScene.Kind.Chapter(checkNotNull(saga.catalog.world(worldID)), number)

    @Test
    fun `given entries in two worlds, when making the film, then scenes run oldest first with a chapter per world`() {
        val quest = saga.quest(months = 2, photos = listOf("p1"))
        val first = saga.first(1, months = 5)
        val boss = saga.boss(1, months = 10)

        val storyboard = saga.storyboard(listOf(boss, first, saga.quest(months = 3), quest))

        assertEquals(
            listOf(
                SagaScene.Kind.Opening,
                chapter("w1", 1),
                SagaScene.Kind.Entry(storyboard.entry(quest)),
                SagaScene.Kind.Entry(storyboard.entry(first)),
                chapter("w2", 2),
                SagaScene.Kind.Entry(storyboard.entry(boss)),
                SagaScene.Kind.Credits(SagaCredits(questsDone = 2, bossesBeaten = 1)),
            ),
            storyboard.scenes.map { it.kind },
        )
        assertEquals(listOf(3.5, 2.5, 2.5, 3.0, 2.5, 3.5, 6.0), storyboard.scenes.map { it.seconds })
    }

    @Test
    fun `given another child's entries, removed content and another year, when making it, then they are left out`() {
        val kept = saga.first(1, months = 11, photos = listOf("p"))
        val events =
            listOf(
                kept,
                saga.event(ProgressEvent.Kind.First("f2"), months = 4, child = saga.sibling),
                saga.event(ProgressEvent.Kind.First("gone"), months = 4),
                saga.first(3, months = 12),
                saga.first(1, months = 11, days = 3),
            )

        val storyboard = saga.storyboard(events, SagaPeriod.Year(1))

        assertEquals(listOf(kept.id), storyboard.entryIDs)
        assertEquals(listOf(4.5), storyboard.secondsOf(listOf(kept)))
    }

    @Test
    fun `given 200 quest photos, when making the film, then it fits in 90 seconds and keeps the first and last`() {
        val events = List(200) { saga.quest(months = 0, days = it, photos = listOf("p$it")) }

        val storyboard = saga.storyboard(events)

        assertTrue(storyboard.seconds <= 90)
        assertTrue(storyboard.entryIDs.size > 1)
        assertEquals(events.first().id, storyboard.entryIDs.first())
        assertEquals(events.last().id, storyboard.entryIDs.last())
        assertEquals(SagaCredits(questsDone = 200, bossesBeaten = 0), storyboard.credits)
    }

    @Test
    fun `given too many bosses without a photo, when making the film, then quest photos go first, then some bosses`() {
        val bosses = (1..30).map { saga.boss(it, months = 1, days = it) }
        val photoBoss = saga.boss(40, months = 3, photos = listOf("p"))
        val quest = saga.quest(months = 2, photos = listOf("q"))

        val storyboard = saga.storyboard(bosses + photoBoss + quest)

        assertTrue(storyboard.seconds <= 90)
        assertFalse(quest.id in storyboard.entryIDs)
        assertTrue(photoBoss.id in storyboard.entryIDs)
        assertTrue(bosses.first().id in storyboard.entryIDs)
        assertTrue(storyboard.entryIDs.size < 31)
    }

    @Test
    fun `given 24 firsts with photos, when making the film, then every one is kept, each at least 3 seconds`() {
        val firsts = (1..24).map { saga.first(it, months = 0, days = it * 7, photos = listOf("p$it")) }
        val quest = saga.quest(months = 1, photos = listOf("q"))

        val storyboard = saga.storyboard(firsts + quest)

        assertEquals(24, storyboard.secondsOf(firsts).size)
        assertTrue(storyboard.secondsOf(firsts).all { it >= 3 })
        assertTrue(storyboard.seconds <= 90)
        assertFalse(quest.id in storyboard.entryIDs)
    }

    @Test
    fun `given more firsts than fit at 3 seconds, when making the film, then all stay and it runs longer`() {
        val storyboard = saga.storyboard((1..30).map { saga.first(it, months = 0, days = it * 7) })

        assertEquals(30, storyboard.entryIDs.size)
        assertTrue(storyboard.seconds > 90)
    }

    @Test
    fun `given many bosses with photos, when making the film, then some go before any first gets shorter`() {
        val bosses = (1..30).map { saga.boss(it, months = 1, days = it, photos = listOf("b$it")) }
        val first = saga.first(1, months = 3, photos = listOf("f"))

        val storyboard = saga.storyboard(bosses + first)

        assertTrue(storyboard.seconds <= 90)
        assertEquals(listOf(4.5), storyboard.secondsOf(listOf(first)))
        assertEquals(bosses.first().id, storyboard.entryIDs.first())
        assertTrue(storyboard.entryIDs.size < 31)
    }

    @Test
    fun `given 100 quest photos, when they are thinned, then the ones kept are spread evenly`() {
        val events = List(100) { saga.quest(months = 0, days = it, photos = listOf("p$it")) }
        val ids = events.map { it.id }

        val kept = saga.storyboard(events).entryIDs.map(ids::indexOf)
        val gaps = kept.zipWithNext { one, next -> next - one }

        assertTrue(kept.size < 100)
        assertTrue(gaps.max() - gaps.min() <= 1)
    }

    @Test
    fun `given firsts with and without photos that don't fit, when making the film, then the time left is shared`() {
        val withPhoto = (1..14).map { saga.first(it, months = 0, days = it, photos = listOf("p$it")) }
        val without = (15..20).map { saga.first(it, months = 0, days = it) }

        val storyboard = saga.storyboard(withPhoto + without)

        assertTrue(storyboard.secondsOf(without).all { it == 3.0 })
        assertTrue(storyboard.secondsOf(withPhoto).all { it > 3 && it < 4.5 })
        assertEquals(90.0, storyboard.seconds, 0.001)
    }

    /** Swift allows a second; a JVM that has just started gets five. */
    @Test
    fun `given 5,000 quest photos and 30 firsts, when making the film, then it is made quickly`() {
        val quests = List(5_000) { saga.quest(months = 0, days = it / 3, photos = listOf("p$it")) }
        val firsts = (1..30).map { saga.first(it, months = 2, days = it) }

        assertTimeoutPreemptively(Duration.ofSeconds(5)) { saga.storyboard(quests + firsts) }
    }

    @Test
    fun `given a film of one world, when making it, then it has no chapter card`() {
        assertTrue(saga.storyboard(listOf(saga.first(1, months = 2)), SagaPeriod.World("w1")).chapters.isEmpty())
    }

    @Test
    fun `given the first year and everything, when making the films, then each is as of its end or now`() {
        assertEquals(saga.date(12), saga.storyboard(emptyList(), SagaPeriod.Year(1)).asOf)
        assertEquals(saga.date(80), saga.storyboard(emptyList()).asOf)
        assertEquals(SagaPeriod.Year(2), saga.storyboard(emptyList(), SagaPeriod.Year(2)).period)
    }

    @Test
    fun `given the first year's film, when drawn, then the child is 11 months`() {
        val storyboard = saga.storyboard(emptyList(), SagaPeriod.Year(1), now = saga.date(30))
        assertEquals(ChildAge.Months(11), storyboard.childAge)
    }

    @Test
    fun `given a year still going, when making its film, then the child is drawn at today's age and it spans to now`() {
        val now = saga.date(26, days = 2)

        val storyboard = saga.storyboard(emptyList(), SagaPeriod.Year(3), now)

        assertEquals(ChildAge.Months(26), storyboard.childAge)
        assertEquals(DateInterval(saga.date(24), now), storyboard.span)
    }

    @Test
    fun `given a finished year, when making its film, then it spans from the birthday to the year's last moment`() {
        val storyboard = saga.storyboard(listOf(saga.first(1, months = 14)), SagaPeriod.Year(2))
        assertEquals(DateInterval(saga.date(12), saga.date(24).minusSeconds(1)), storyboard.span)
    }

    @Test
    fun `given a world left behind, when making its film, then it ends at the last moment of the world`() {
        val storyboard = saga.storyboard(emptyList(), SagaPeriod.World("w1"))

        assertEquals(saga.date(0), storyboard.span.start)
        assertEquals(storyboard.asOf.minusSeconds(1), storyboard.span.end)
        assertTrue(storyboard.asOf < saga.date(80))
    }

    @Test
    fun `given the last world, which never ends, when making its film, then it runs from its first day to now`() {
        val open =
            SagaFixtures(
                worlds =
                    listOf(
                        SagaFixtures.world("w1", 1, WorldSpan.Months(0, 41)),
                        SagaFixtures.world("w2", 2, WorldSpan.Months(42, null)),
                    ),
            )

        val storyboard = open.storyboard(emptyList(), SagaPeriod.World("w2"))

        assertEquals(DateInterval(open.date(42), open.date(80)), storyboard.span)
    }

    @Test
    fun `given the whole saga, when making its film, then it runs from the birth day, or an earlier entry's, to now`() {
        val storyboard = saga.storyboard(listOf(saga.first(1, months = 3)))

        assertEquals(DateInterval(saga.date(0), saga.date(80)), storyboard.span)
        assertEquals(saga.date(-1), saga.storyboard(listOf(saga.first(1, months = -1))).span.start)
    }

    @Test
    fun `given no entries, when making the film, then it is the opening and the credits`() {
        assertEquals(
            listOf(SagaScene.Kind.Opening, SagaScene.Kind.Credits(SagaCredits(questsDone = 0, bossesBeaten = 0))),
            saga.storyboard(emptyList(), SagaPeriod.Year(1)).scenes.map { it.kind },
        )
    }

    @Test
    fun `given a period that hasn't started, when making the film, then there is none`() {
        val cast = SagaCast(testDadProfile, saga.child)
        val film = SagaStoryboard.make(emptyList(), cast, SagaPeriod.Year(9), saga.catalog, saga.date(80), saga.zone)
        assertNull(film)
    }

    @Test
    fun `given a first with five photos, when making the film, then its card is followed by three more, in order`() {
        val first = saga.first(1, months = 2, photos = listOf("p1", "p2", "p3", "p4", "p5"))
        val quest = saga.quest(months = 3, photos = listOf("q1", "q2"))

        val storyboard = saga.storyboard(listOf(first, quest))
        val firstEntry = storyboard.entry(first)
        val questEntry = storyboard.entry(quest)

        assertEquals(
            listOf(
                SagaScene.Kind.Opening,
                SagaScene.Kind.Entry(firstEntry),
                SagaScene.Kind.Photo(firstEntry, "p2"),
                SagaScene.Kind.Photo(firstEntry, "p3"),
                SagaScene.Kind.Photo(firstEntry, "p4"),
                SagaScene.Kind.Entry(questEntry),
                SagaScene.Kind.Photo(questEntry, "q2"),
                SagaScene.Kind.Credits(SagaCredits(questsDone = 1, bossesBeaten = 0)),
            ),
            storyboard.scenes.map { it.kind },
        )
        assertEquals(listOf(3.5, 4.5, 2.5, 2.5, 2.5, 2.5, 2.5, 6.0), storyboard.scenes.map { it.seconds })
    }
}

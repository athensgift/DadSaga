package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `AuthorshipTests`: a parent's standing comes only from their own entries, the family's story from
 * everyone's (ADR-0065 §3).
 */
class AuthorshipTests {
    private val anna = UUID.randomUUID()
    private val niko = UUID.randomUUID()

    private fun mine(
        kind: ProgressEvent.Kind,
        child: UUID,
        seconds: Long,
    ) = event(kind, child, seconds)

    private fun partners(
        kind: ProgressEvent.Kind,
        child: UUID,
        seconds: Long,
    ) = event(kind, child, seconds, author = partner)

    @Test
    fun `given mine and a partner's quests, bosses and firsts, when counting mine, then they are as mine alone`() {
        val mine = listOf(mine(ProgressEvent.Kind.Quest("q1"), anna, 1), mine(ProgressEvent.Kind.Boss("b1"), anna, 2))
        val theirs =
            listOf(
                partners(ProgressEvent.Kind.Quest("q2"), anna, 3),
                partners(ProgressEvent.Kind.Quest("q1"), niko, 4),
                partners(ProgressEvent.Kind.Boss("b1"), niko, 5),
                partners(ProgressEvent.Kind.First("f1"), anna, 6),
            )

        val alone = progress(mine)
        val together = progress(mine + theirs)

        assertEquals(alone, together)
        assertEquals(120, together.totalXP)
        assertEquals(2, together.cardsDone)
        assertEquals(SkillGrowth.all(alone, fixtureCatalog), SkillGrowth.all(together, fixtureCatalog))
        assertTrue(together.defeatedBossIDs(niko).isEmpty())
        assertTrue(together.questCompletions(niko).isEmpty())
        val world = checkNotNull(fixtureCatalog.world("w1"))
        assertEquals(WorldProgress(0, 0), together.progress(world, fixtureCatalog, niko))
    }

    @Test
    fun `given only a partner's entries, when reading my title, then I hold the first and have nothing counted`() {
        val theirs =
            List(5) { partners(ProgressEvent.Kind.Quest("q"), anna, it.toLong()) } +
                partners(ProgressEvent.Kind.Boss("b"), anna, 9)

        val progress = progress(theirs, titleCatalog)
        val standing = DadStanding.of(progress, titleCatalog, KeptStanding())

        assertEquals(DadProgress.NONE, progress)
        assertEquals("t0", standing.title?.id)
        assertTrue(standing.gear.isEmpty())
    }

    @Test
    fun `given a first the partner captured, when reading the moments, then it is captured, as theirs`() {
        val theirs = partners(ProgressEvent.Kind.First("f1"), anna, 1)

        val moments = FamilyMoments(listOf(theirs), fixtureCatalog)

        assertEquals(setOf("f1"), moments.capturedFirstIDs(anna))
        assertEquals(listOf(partner), moments.moments(anna).map { it.authorID })
        assertEquals(0, progress(listOf(theirs)).totalXP)
    }

    @Test
    fun `given a first both captured before a sync, when counting, then the family has the earlier, each their own`() {
        val theirs = partners(ProgressEvent.Kind.First("f1"), anna, 1)
        val mine = mine(ProgressEvent.Kind.First("f1"), anna, 2)
        val events = listOf(mine, theirs)

        assertEquals(listOf(theirs.id), FamilyMoments(events, fixtureCatalog).moments(anna).map { it.eventID })
        assertEquals(30, progress(events).totalXP)
        assertEquals(listOf(mine.id, theirs.id), Timeline.entries(events, fixtureCatalog).map { it.id })
    }

    /** Unlike the Swift test's ids, these differ in the high half's sign: Java's `UUID.compareTo` picks the other. */
    @Test
    fun `given a first both captured on the same date, in either order, then the lower id's is the child's`() {
        val lower = UUID.fromString("0A000000-0000-4000-8000-000000000001")
        val higher = UUID.fromString("F0000000-0000-4000-8000-000000000001")
        val date = Instant.ofEpochSecond(5)
        val theirs = ProgressEvent(lower, partner, ProgressEvent.Kind.First("f1"), anna, date)
        val mine = ProgressEvent(higher, testDad, ProgressEvent.Kind.First("f1"), anna, date)

        val one = FamilyMoments(listOf(mine, theirs), fixtureCatalog).moments(anna)
        val other = FamilyMoments(listOf(theirs, mine), fixtureCatalog).moments(anna)

        assertEquals(one, other)
        assertEquals(listOf(partner), one.map { it.authorID })
    }

    @Test
    fun `given a boss both beat with one child, when counting and filming, then mine counts once and both play`() {
        val saga = SagaFixtures()
        val mine = saga.boss(1, months = 1)
        val theirs = saga.boss(1, months = 2).copy(authorID = partner)
        val events = listOf(mine, theirs, saga.boss(1, months = 3))

        val film = saga.storyboard(events)

        assertEquals(1, progress(events, saga.catalog).cardsDone)
        assertEquals(listOf(mine.id, theirs.id), film.entryIDs)
        assertEquals(SagaCredits(questsDone = 0, bossesBeaten = 1), film.credits)
    }

    @Test
    fun `given the partner's quest with a photo and a first, when making my film, then they play, the credits mine`() {
        val saga = SagaFixtures()
        val events =
            listOf(
                saga.quest(months = 1, photos = listOf("p1")),
                saga.quest(months = 2, author = partner, photos = listOf("p2")),
                saga.first(1, months = 3).copy(authorID = partner),
            )

        val film = saga.storyboard(events)

        assertEquals(events.map { it.id }, film.entryIDs)
        assertEquals(SagaCredits(questsDone = 1, bossesBeaten = 0), film.credits)
    }

    @Test
    fun `given the partner's entry in a year of nothing of mine, when listing films, then that year has one`() {
        val saga = SagaFixtures()
        val periods = saga.available(listOf(saga.quest(months = 14, author = partner)), saga.date(30))

        assertTrue(SagaPeriod.Year(2) in periods)
        assertFalse(SagaPeriod.Year(1) in periods)
    }

    @Test
    fun `given many of the partner's entries, when a deletion keeps my title, then it is the title mine reach`() {
        val mine = listOf(mine(ProgressEvent.Kind.Quest("q"), anna, 1))
        val theirs =
            List(12) { partners(ProgressEvent.Kind.Quest("q"), anna, 2L + it) } +
                listOf(
                    partners(ProgressEvent.Kind.Boss("b"), anna, 20),
                    partners(ProgressEvent.Kind.Boss("b2"), anna, 21),
                )

        val standing = DadStanding.of(progress(mine + theirs, titleCatalog), titleCatalog, KeptStanding())

        assertEquals("t1", standing.titleToKeep?.id)
    }
}

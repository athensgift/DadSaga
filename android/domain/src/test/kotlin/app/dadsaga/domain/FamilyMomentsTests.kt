package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

/**
 * The moments half of the Swift core's `ProgressionTests` (`momentsNewestFirst`, `momentCarriesPhotos`),
 * `AuthorshipTests` (`partnersFirstIsTheFamilys`, `firstCapturedTwice`, `sameDateCaptureIsTheSameEverywhere`) and
 * `FormerIDsTests` (`renamedFirstStaysAMoment`, `weeklyQuestDoneUnderFormerID`). Their `DadProgress` lines join with
 * 1.4a.
 */
class FamilyMomentsTests {
    private val anna = UUID.randomUUID()
    private val firsts = listOf(first("f1", order = 1), first("f-new", order = 2).copy(formerIDs = listOf("f-old")))
    private val catalog =
        ContentCatalog(
            worlds = emptyList(),
            quests = listOf(quest("q-new", world = "w1").copy(formerIDs = listOf("q-old"))),
            bosses = emptyList(),
            firsts = firsts,
        )

    @Test
    fun `given firsts captured on different days, when listing moments, then they come newest first with notes`() {
        val two = ContentCatalog(emptyList(), emptyList(), emptyList(), listOf(first("a", 1), first("b", 2)))
        val events =
            listOf(
                event(ProgressEvent.Kind.First("a"), anna, 100, note = "πρώτο"),
                event(ProgressEvent.Kind.First("b"), anna, 200),
            )

        val moments = FamilyMoments(events, two).moments(anna)

        assertEquals(listOf("b", "a"), moments.map { it.first.id })
        assertEquals(listOf(null, "πρώτο"), moments.map { it.note })
    }

    @Test
    fun `given a first with three photos, when listing moments, then it keeps them in order, the first the cover`() {
        val moment =
            FamilyMoments(listOf(event(ProgressEvent.Kind.First("f1"), anna, photos = listOf("c", "a", "b"))), catalog)
                .moments(anna)
                .first()

        assertEquals(listOf("c", "a", "b"), moment.photoIDs)
        assertEquals("c", moment.coverPhotoID)
    }

    @Test
    fun `given a first the partner captured, when reading the moments, then it is captured, as theirs`() {
        val moments = FamilyMoments(listOf(event(ProgressEvent.Kind.First("f1"), anna, 1, author = partner)), catalog)

        assertEquals(setOf("f1"), moments.capturedFirstIDs(anna))
        assertEquals(listOf(partner), moments.moments(anna).map { it.authorID })
    }

    @Test
    fun `given a first both captured before either synced, when counting, then the family has the earlier`() {
        val theirs = event(ProgressEvent.Kind.First("f1"), anna, 1, author = partner)
        val mine = event(ProgressEvent.Kind.First("f1"), anna, 2)
        val events = listOf(mine, theirs)

        assertEquals(listOf(theirs.id), FamilyMoments(events, catalog).moments(anna).map { it.eventID })
        assertEquals(listOf(mine.id, theirs.id), Timeline.entries(events, catalog).map { it.id })
    }

    /** Ids whose halves differ in sign, so Java's `UUID.compareTo` would pick the other one. */
    @Test
    fun `given a first both captured on the same date, in either order, then the lower id's is the child's`() {
        val lower = UUID.fromString("0A000000-0000-4000-8000-000000000001")
        val higher = UUID.fromString("F0000000-0000-4000-8000-000000000001")
        val date = Instant.ofEpochSecond(5)
        val theirs = ProgressEvent(lower, partner, ProgressEvent.Kind.First("f1"), anna, date)
        val mine = ProgressEvent(higher, testDad, ProgressEvent.Kind.First("f1"), anna, date)

        val one = FamilyMoments(listOf(mine, theirs), catalog).moments(anna)
        val other = FamilyMoments(listOf(theirs, mine), catalog).moments(anna)

        assertEquals(one, other)
        assertEquals(listOf(partner), one.map { it.authorID })
    }

    @Test
    fun `given a first captured before it was renamed, when reading the moments, then it is still there`() {
        val moments = FamilyMoments(listOf(event(ProgressEvent.Kind.First("f-old"), anna)), catalog)

        assertEquals(listOf("f-new"), moments.moments(anna).map { it.first.id })
        assertEquals(setOf("f-new"), moments.capturedFirstIDs(anna))
    }

    @Test
    fun `given this week's quest done under its old id, when checking the week, then it is done`() {
        val week = DateInterval(Instant.EPOCH, Instant.EPOCH.plusSeconds(7 * 24 * 3_600L))

        assertTrue(
            WeeklyQuest.isDone(
                catalog.quests[0],
                anna,
                week,
                listOf(event(ProgressEvent.Kind.Quest("q-old"), anna, 60)),
            ),
        )
    }
}

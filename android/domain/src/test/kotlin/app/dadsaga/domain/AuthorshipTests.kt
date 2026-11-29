package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `AuthorshipTests`, so far `partnersFirstIsTheFamilys`, `firstCapturedTwice` and
 * `sameDateCaptureIsTheSameEverywhere` without their `DadProgress` lines, which join with 1.4a.
 */
class AuthorshipTests {
    private val anna = UUID.randomUUID()

    @Test
    fun `given a first the partner captured, when reading the moments, then it is captured, as theirs`() {
        val moments =
            FamilyMoments(listOf(event(ProgressEvent.Kind.First("f1"), anna, 1, author = partner)), fixtureCatalog)

        assertEquals(setOf("f1"), moments.capturedFirstIDs(anna))
        assertEquals(listOf(partner), moments.moments(anna).map { it.authorID })
    }

    @Test
    fun `given a first both captured before either synced, then the family has the earlier`() {
        val theirs = event(ProgressEvent.Kind.First("f1"), anna, 1, author = partner)
        val mine = event(ProgressEvent.Kind.First("f1"), anna, 2)
        val events = listOf(mine, theirs)

        assertEquals(listOf(theirs.id), FamilyMoments(events, fixtureCatalog).moments(anna).map { it.eventID })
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
}

package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * The Swift core's `DadProgressTests` (in `ProgressionTests.swift`), so far its moments half: `momentsNewestFirst`,
 * `momentCarriesPhotos`, and the moments lines of `perChild` and `firstCountsOnceWithoutSkill`. `DadProgress`'s own
 * tests join with 1.4a.
 */
class DadProgressTests {
    private val child = UUID.randomUUID()

    @Test
    fun `given firsts captured on different days, when listing moments, then they come newest first with notes`() {
        val two = ContentCatalog(emptyList(), emptyList(), emptyList(), listOf(first("a", 1), first("b", 2)))
        val events =
            listOf(
                event(ProgressEvent.Kind.First("a"), child, 100, note = "πρώτο"),
                event(ProgressEvent.Kind.First("b"), child, 200),
            )

        val moments = FamilyMoments(events, two).moments(child)

        assertEquals(listOf("b", "a"), moments.map { it.first.id })
        assertEquals(listOf(null, "πρώτο"), moments.map { it.note })
    }

    @Test
    fun `given a first with three photos, when listing moments, then it keeps them in order, the first the cover`() {
        val captured = event(ProgressEvent.Kind.First("f1"), child, photos = listOf("c", "a", "b"))

        val moment = FamilyMoments(listOf(captured), fixtureCatalog).moments(child).first()

        assertEquals(listOf("c", "a", "b"), moment.photoIDs)
        assertEquals("c", moment.coverPhotoID)
    }

    @Test
    fun `given entries for two children, when reading the moments, then each child has only their own firsts`() {
        val anna = UUID.randomUUID()
        val niko = UUID.randomUUID()
        val events =
            listOf(
                event(ProgressEvent.Kind.Quest("q1"), anna),
                event(ProgressEvent.Kind.Boss("b1"), anna),
                event(ProgressEvent.Kind.Boss("b1"), niko),
                event(ProgressEvent.Kind.First("f1"), niko),
            )

        val moments = FamilyMoments(events, fixtureCatalog)

        assertTrue(moments.capturedFirstIDs(anna).isEmpty())
        assertEquals(setOf("f1"), moments.capturedFirstIDs(niko))
    }

    @Test
    fun `given a first captured twice, when reading the moments, then it is captured once`() {
        val events = listOf(event(ProgressEvent.Kind.First("f1"), child), event(ProgressEvent.Kind.First("f1"), child))

        val moments = FamilyMoments(events, fixtureCatalog)

        assertEquals(setOf("f1"), moments.capturedFirstIDs(child))
        assertEquals(1, moments.moments(child).size)
    }
}

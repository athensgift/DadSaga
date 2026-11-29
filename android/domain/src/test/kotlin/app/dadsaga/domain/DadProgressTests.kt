package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.UUID

/** The Swift core's `DadProgressTests` (in `ProgressionTests.swift`), and one Kotlin-only test on 32-bit sums. */
class DadProgressTests {
    private val child = UUID.randomUUID()

    @Test
    fun `given repeated quests, when aggregating, then each completion adds XP to total and skill`() {
        val events = listOf(event(ProgressEvent.Kind.Quest("q1"), child), event(ProgressEvent.Kind.Quest("q1"), child))

        val progress = progress(events)

        assertEquals(40, progress.totalXP)
        assertEquals(40, progress.skillXP[Skill.CARE])
        assertEquals(mapOf("q1" to 2), progress.questCompletions(child))
    }

    @Test
    fun `given two children, when aggregating, then XP is shared but quests, bosses and firsts are kept per child`() {
        val anna = UUID.randomUUID()
        val niko = UUID.randomUUID()
        val events =
            listOf(
                event(ProgressEvent.Kind.Quest("q1"), anna),
                event(ProgressEvent.Kind.Boss("b1"), anna),
                event(ProgressEvent.Kind.Boss("b1"), niko),
                event(ProgressEvent.Kind.First("f1"), niko),
            )

        val progress = progress(events)
        val moments = FamilyMoments(events, fixtureCatalog)

        assertEquals(20 + 100 + 100 + 30, progress.totalXP)
        assertEquals(mapOf("q1" to 1), progress.questCompletions(anna))
        assertTrue(progress.questCompletions(niko).isEmpty())
        assertEquals(setOf("b1"), progress.defeatedBossIDs(anna))
        assertEquals(setOf("b1"), progress.defeatedBossIDs(niko))
        assertTrue(moments.capturedFirstIDs(anna).isEmpty())
        assertEquals(setOf("f1"), moments.capturedFirstIDs(niko))
        assertEquals(setOf("b1"), progress.allDefeatedBossIDs)
    }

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
    fun `given a quest with photos and no note, when asking for the last journal, then the photos make one`() {
        val withPhotos = event(ProgressEvent.Kind.Quest("q1"), child, photos = listOf("a", "b"))

        val progress = progress(listOf(withPhotos, event(ProgressEvent.Kind.Quest("q2"), child)))

        assertEquals(listOf("a", "b"), progress.lastJournal(ProgressEvent.Kind.Quest("q1"), child)?.photoIDs)
        assertNull(progress.lastJournal(ProgressEvent.Kind.Quest("q2"), child))
    }

    @Test
    fun `given a boss defeated twice, when aggregating, then XP is counted once`() {
        val events = listOf(event(ProgressEvent.Kind.Boss("b1"), child), event(ProgressEvent.Kind.Boss("b1"), child))

        val progress = progress(events)

        assertEquals(100, progress.totalXP)
        assertEquals(setOf("b1"), progress.defeatedBossIDs(child))
    }

    @Test
    fun `given a first captured twice, when aggregating, then XP is counted once and no skill gets XP`() {
        val events = listOf(event(ProgressEvent.Kind.First("f1"), child), event(ProgressEvent.Kind.First("f1"), child))

        val progress = progress(events)
        val moments = FamilyMoments(events, fixtureCatalog)

        assertEquals(30, progress.totalXP)
        assertTrue(progress.skillXP.isEmpty())
        assertEquals(setOf("f1"), moments.capturedFirstIDs(child))
        assertEquals(1, moments.moments(child).size)
    }

    @Test
    fun `given an event for removed content, when aggregating, then it is ignored`() {
        assertEquals(0, progress(listOf(event(ProgressEvent.Kind.Quest("gone"), child))).totalXP)
    }

    /**
     * Kotlin only: Swift's `Int` is 64-bit and its `+` traps, Kotlin's `Int` is 32-bit and wraps. A total past
     * `Int.MAX_VALUE` throws, never wrapping to a lower total, and so a lower title.
     */
    @Test
    fun `given XP past the largest Int, when aggregating, then it throws rather than wrap to a lower total`() {
        val huge =
            ContentCatalog(
                worlds = emptyList(),
                quests = listOf(quest("big", world = "w1").copy(xp = Int.MAX_VALUE)),
                bosses = emptyList(),
                firsts = emptyList(),
            )
        val once = listOf(event(ProgressEvent.Kind.Quest("big"), child))

        assertEquals(Int.MAX_VALUE, progress(once, huge).totalXP)
        assertThrows<ArithmeticException> { progress(once + event(ProgressEvent.Kind.Quest("big"), child), huge) }
    }
}

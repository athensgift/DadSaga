package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * The Swift core's `TimelineTests`. Where Swift asserts `DadProgress`, this asserts [Timeline.countedEntries], which it
 * reads; `DadProgress`'s own lines join with 1.4a.
 */
class TimelineTests {
    private val anna = UUID.randomUUID()
    private val niko = UUID.randomUUID()
    private val catalog =
        ContentCatalog(
            worlds = listOf(World("w1", order = 1, title = text, tagline = text, span = WorldSpan.Months(0, 24))),
            quests = listOf(quest("q1", world = "w1").copy(xp = 20)),
            bosses = listOf(boss("b1")),
            firsts = listOf(first("f1", order = 1)),
        )

    @Test
    fun `given quests, bosses and firsts, when building, then they come newest first with their details`() {
        val events =
            listOf(
                event(ProgressEvent.Kind.Quest("q1"), anna, 1),
                event(ProgressEvent.Kind.First("f1"), niko, 3, note = "χαμόγελο", photos = listOf("p1", "p2")),
                event(ProgressEvent.Kind.Boss("b1"), anna, 2),
            )

        val entries = Timeline.entries(events, catalog)

        assertEquals(listOf(events[1].id, events[2].id, events[0].id), entries.map { it.id })
        assertEquals(listOf(30, 100, 20), entries.map { it.xp })
        assertEquals(niko, entries.first().childID)
        assertEquals("χαμόγελο", entries.first().note)
        assertEquals(listOf("p1", "p2"), entries.first().photoIDs)
        assertEquals("p1", entries.first().coverPhotoID)
    }

    @Test
    fun `given a boss twice for one child and once for another, then each is listed, counted once per child`() {
        val events =
            listOf(
                event(ProgressEvent.Kind.Boss("b1"), anna, 1),
                event(ProgressEvent.Kind.Boss("b1"), anna, 2),
                event(ProgressEvent.Kind.Boss("b1"), niko, 3),
            )

        val entries = Timeline.entries(events, catalog)

        assertEquals(listOf(niko, anna, anna), entries.map { it.childID })
        assertEquals(listOf(testDad, testDad, testDad), entries.map { it.authorID })
        assertEquals(2, Timeline.countedEntries(events, catalog).size)
    }

    @Test
    fun `given a boss and a first with the same id for one child, when building, then both count`() {
        val same = ContentCatalog(catalog.worlds, emptyList(), listOf(boss("same")), listOf(first("same", order = 1)))
        val events =
            listOf(event(ProgressEvent.Kind.Boss("same"), anna, 1), event(ProgressEvent.Kind.First("same"), anna, 2))

        assertEquals(listOf(30, 100), Timeline.entries(events, same).map { it.xp })
        assertEquals(130, Timeline.countedEntries(events, same).sumOf { it.xp })
    }

    @Test
    fun `given an event for content that no longer exists, when building, then it is skipped`() {
        assertTrue(Timeline.entries(listOf(event(ProgressEvent.Kind.Quest("gone"), anna, 1)), catalog).isEmpty())
    }
}

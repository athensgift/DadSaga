package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `FormerIDsTests`, so far the parts on this PR's rules: `renamedFirstStaysAMoment`,
 * `weeklyQuestDoneUnderFormerID`, and the timeline lines of `renamedQuestKeepsItsXP` and `renamedBossCountsOnce`, where
 * [Timeline.countedEntries] stands for `DadProgress`. The rest joins with 1.4a and 2.1.
 */
class FormerIDsTests {
    private val anna = UUID.randomUUID()
    private val catalog =
        ContentCatalog(
            worlds = listOf(World("w1", order = 1, title = text, tagline = text, span = WorldSpan.Months(0, 8))),
            quests = listOf(quest("q-new", world = "w1").copy(xp = 20, formerIDs = listOf("q-old"))),
            bosses = listOf(boss("b-new").copy(formerIDs = listOf("b-old"))),
            firsts = listOf(first("f-new", order = 1).copy(formerIDs = listOf("f-old"))),
        )

    @Test
    fun `given a quest done before it was renamed, when listing the timeline, then it is under the current card`() {
        val entry = Timeline.entries(listOf(event(ProgressEvent.Kind.Quest("q-old"), anna)), catalog).single()

        assertEquals(TimelineEntry.Kind.Quest(catalog.quests[0]), entry.kind)
        assertEquals(
            20,
            Timeline
                .countedEntries(
                    listOf(event(ProgressEvent.Kind.Quest("q-old"), anna)),
                    catalog,
                ).sumOf {
                    it.xp
                },
        )
    }

    @Test
    fun `given a boss beaten under its old id and again under the new one, then both list and it counts once`() {
        val events =
            listOf(event(ProgressEvent.Kind.Boss("b-old"), anna, 1), event(ProgressEvent.Kind.Boss("b-new"), anna, 2))

        assertEquals(2, Timeline.entries(events, catalog).size)
        assertEquals(listOf(events[0].id), Timeline.countedEntries(events, catalog).map { it.id })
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
        val done = listOf(event(ProgressEvent.Kind.Quest("q-old"), anna, 60))

        assertTrue(WeeklyQuest.isDone(catalog.quests[0], anna, week, done))
    }
}

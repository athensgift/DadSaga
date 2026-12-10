package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

/**
 * The Swift core's `FormerIDsTests`: a renamed card keeps everything the dad recorded under its old id (ADR-0048 §5).
 */
class FormerIDsTests {
    private val anna = UUID.randomUUID()
    private val catalog =
        ContentCatalog(
            worlds = listOf(World("w1", order = 1, title = text, tagline = text, span = WorldSpan.Months(0, 8))),
            quests = listOf(quest("q-new", world = "w1").copy(xp = 20, formerIDs = listOf("q-old"))),
            bosses = listOf(boss("b-new").copy(formerIDs = listOf("b-old"))),
            firsts = listOf(first("f-new", order = 1).copy(formerIDs = listOf("f-old"))),
            gear =
                listOf(
                    // The renamed item first, so it isn't the slot's best: only its former id can choose it.
                    GearItem("cloth", Skill.CARE, "burpCloth", text, formerIDs = listOf("rag")),
                    GearItem("mug", Skill.CARE, "mug", text),
                ),
            heroClasses =
                listOf(
                    HeroClass("h1", order = 1, title = text, tagline = text, look = "hero"),
                    HeroClass(
                        "h2",
                        order = 2,
                        title = text,
                        tagline = text,
                        look = "chef",
                        formerIDs = listOf("h-old"),
                    ),
                ),
        )

    @Test
    fun `given a quest done before it was renamed, when counting, then its XP and the quest are still the dad's`() {
        val events = listOf(event(ProgressEvent.Kind.Quest("q-old"), anna))

        val progress = progress(events, catalog)

        assertEquals(20, progress.totalXP)
        assertEquals(20, progress.skillXP[Skill.CARE])
        assertEquals(mapOf("q-new" to 1), progress.questCompletions(anna))
        assertEquals(TimelineEntry.Kind.Quest(catalog.quests[0]), Timeline.entries(events, catalog).single().kind)
    }

    @Test
    fun `given a boss beaten under its old id and again under the new one, then both list and it counts once`() {
        val events =
            listOf(event(ProgressEvent.Kind.Boss("b-old"), anna, 1), event(ProgressEvent.Kind.Boss("b-new"), anna, 2))

        val progress = progress(events, catalog)

        assertEquals(100, progress.totalXP)
        assertEquals(setOf("b-new"), progress.defeatedBossIDs(anna))
        assertEquals(2, Timeline.entries(events, catalog).size)
        assertEquals(1, progress.cardsDone)
    }

    @Test
    fun `given a first captured before it was renamed, when reading the moments, then it is still there`() {
        val moments = FamilyMoments(listOf(event(ProgressEvent.Kind.First("f-old"), anna)), catalog)

        assertEquals(listOf("f-new"), moments.moments(anna).map { it.first.id })
        assertEquals(setOf("f-new"), moments.capturedFirstIDs(anna))
    }

    @Test
    fun `given an item chosen before it was renamed, when dressing the hero, then it is still worn`() {
        val worn = GearRules.equipped(catalog.gear, Outfit(mapOf(Skill.CARE to OutfitChoice.Item("rag"))))

        assertEquals(listOf("mug"), GearRules.equipped(catalog.gear).map { it.id })
        assertEquals(listOf("cloth"), worn.map { it.id })
    }

    @Test
    fun `given a world's film offer answered before its rename, when it shows again, then nothing is offered`() {
        val renamed = SagaFixtures.world("w1-new", 1, WorldSpan.Months(0, 8)).copy(formerIDs = listOf("w1"))
        val saga = SagaFixtures(worlds = listOf(renamed, SagaFixtures.world("w2", 2, WorldSpan.Months(9, null))))
        val events = listOf(saga.quest(months = 3))
        assertEquals(SagaPeriod.World("w1-new"), saga.occasion(events, months = 9)?.period)

        val answeredBefore = "${saga.child.id.uuidString}/world/w1"
        assertNull(saga.occasion(events, months = 9, answered = setOf(answeredBefore)))
    }

    @Test
    fun `given this week's quest done under its old id, when checking the week, then it is done`() {
        val week = DateInterval(Instant.EPOCH, Instant.EPOCH.plusSeconds(7 * 24 * 3_600L))
        val done = listOf(event(ProgressEvent.Kind.Quest("q-old"), anna, 60))

        assertTrue(WeeklyQuest.isDone(catalog.quests[0], anna, week, done))
    }

    @Test
    fun `given a hero id the content no longer has, when finding the dad's hero, then it is the first one`() {
        val child = Child(name = "Άννα", birthDay = CalendarDay.of(2025, 3, 15))

        assertEquals("h1", catalog.hero(PlayerProfile(UUID.randomUUID(), listOf(child), heroClassID = "gone"))?.id)
        assertEquals("h2", catalog.hero(PlayerProfile(UUID.randomUUID(), listOf(child), heroClassID = "h-old"))?.id)
    }
}

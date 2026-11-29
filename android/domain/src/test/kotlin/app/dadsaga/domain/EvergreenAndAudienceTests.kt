package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/** The Swift core's `EvergreenAndAudienceTests`. */
class EvergreenAndAudienceTests {
    private val first = World("w1", 1, text, text, WorldSpan.Months(0, 8))
    private val second = World("w2", 2, text, text, WorldSpan.Months(9, 24))
    private val third = World("w3", 3, text, text, WorldSpan.Months(25, null))
    private val noYounger = FamilyFacts(hasPartner = true, hasOlderSibling = true, hasYoungerSibling = false)

    private val catalog =
        ContentCatalog(
            worlds = listOf(third, first, second),
            quests =
                listOf(
                    quest("w2-own", "w2", minAge = 9),
                    quest("w1-plain", "w1"),
                    quest("w1-late", "w1", minAge = 30, evergreen = true),
                    quest("w2-ever", "w2", minAge = 9, evergreen = true),
                    quest("w1-ever", "w1", evergreen = true),
                    quest("w3-own", "w3", minAge = 25),
                    quest("w3-ever", "w3", minAge = 25, evergreen = true),
                ),
            bosses =
                listOf(
                    boss("b-plain"),
                    boss("b-younger", onlyFor = setOf(Audience.YOUNGER_SIBLING)),
                    boss("b-ever", evergreen = true),
                    boss("b-w2", world = "w2", minAge = 9),
                ),
            firsts = emptyList(),
        )

    private fun quests(
        world: World,
        months: Int,
        family: FamilyFacts = everyone,
    ) = UnlockRules.quests(world, catalog, ChildAge.Months(months), family).map { it.id }

    private fun bosses(
        world: World,
        age: ChildAge,
        family: FamilyFacts = everyone,
    ) = UnlockRules.bosses(world, catalog, age, family).map { it.id }

    @Test
    fun `given an evergreen quest, when showing a later world, then it follows that world's own quests`() {
        assertEquals(listOf("w3-own", "w3-ever", "w1-ever", "w2-ever"), quests(third, 26))
    }

    @Test
    fun `given an evergreen quest, when showing its own or an earlier world, then it is there once, not earlier`() {
        assertEquals(listOf("w1-plain", "w1-ever"), quests(first, 26))
        assertEquals(listOf("w2-own", "w2-ever", "w1-ever"), quests(second, 26))
    }

    @Test
    fun `given an evergreen quest with a later minimum age, when the child is younger, then it is not shown`() {
        assertFalse("w1-late" in quests(third, 26))
        assertTrue("w1-late" in quests(third, 30))
    }

    @Test
    fun `given an evergreen boss, when showing later worlds, then it follows their own, not in an earlier one`() {
        assertEquals(listOf("b-w2", "b-ever"), bosses(second, ChildAge.Months(10)))
        assertEquals(listOf("b-ever"), bosses(third, ChildAge.Months(30)))
        assertEquals(listOf("b-plain", "b-younger", "b-ever"), bosses(first, ChildAge.Months(30)))
    }

    @Test
    fun `given a boss for a child with a younger sibling, when the family has none, then it is not offered`() {
        assertEquals(listOf("b-plain", "b-ever"), bosses(first, ChildAge.Months(0), noYounger))
    }

    @Test
    fun `given bosses beaten, evergreen or now for someone else, when counting a world, then each counts in its own`() {
        val child = UUID.randomUUID()
        val events =
            listOf("w1-ever", "w1-plain", "w1-plain", "w2-own").map { event(ProgressEvent.Kind.Quest(it), child) } +
                listOf("b-plain", "b-younger", "b-ever").map { event(ProgressEvent.Kind.Boss(it), child) }

        val progress = progress(events, catalog)

        assertEquals(WorldProgress(questsDone = 2, bossesDone = 3), progress.progress(first, catalog, child))
        assertEquals(WorldProgress(questsDone = 1, bossesDone = 0), progress.progress(second, catalog, child))
        assertEquals(WorldProgress(0, 0), progress.progress(first, catalog, UUID.randomUUID()))
    }

    @Test
    fun `given a world the child's age hasn't reached, when asking, then it is ahead, reached worlds never are`() {
        assertTrue(UnlockRules.isAhead(third, ChildAge.Months(10)))
        assertTrue(UnlockRules.isAhead(second, ChildAge.BeforeBirth))
        assertFalse(UnlockRules.isAhead(second, ChildAge.Months(10)))
        assertFalse(UnlockRules.isAhead(first, ChildAge.Months(30)))
    }

    @Test
    fun `given a world ahead, when its quests are offered, then all its own and the evergreen ones before show`() {
        assertEquals(listOf("w3-own", "w3-ever", "w1-late", "w1-ever", "w2-ever"), quests(third, 10))
    }

    @Test
    fun `given a world ahead, when its bosses are offered, then the age goes but who a card is for stays`() {
        assertEquals(listOf("b-w2", "b-ever"), bosses(second, ChildAge.BeforeBirth, noYounger))
    }

    @Test
    fun `given a retired quest in a world ahead, when its quests are offered, then it still doesn't show`() {
        val retired = quest("w3-old", "w3", minAge = 25, retired = true)
        val catalog = ContentCatalog(listOf(first, second, third), listOf(retired), emptyList(), emptyList())
        assertTrue(UnlockRules.quests(third, catalog, ChildAge.Months(10), everyone).isEmpty())
    }

    @Test
    fun `given a link to a card of a world ahead, when asking if it is offered, then the child's age decides`() {
        val quest = checkNotNull(catalog.quest("w3-own"))
        assertFalse(UnlockRules.isOffered(quest, catalog, ChildAge.Months(10), everyone))
        assertTrue(UnlockRules.isOffered(quest, catalog, ChildAge.Months(26), everyone))
    }
}

package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** The Swift core's `BeforeBirthTests` (ADR-0053), but the profile's validation (`ProfileRulesTests`). */
class BeforeBirthTests {
    private val today = day(2026, 11, 21)
    private val harbour = World("w0", 0, text, text, WorldSpan.BeforeBirth)
    private val swamp = World("w1", 1, text, text, WorldSpan.Months(0, 8))
    private val plains = World("w2", 2, text, text, WorldSpan.Months(9, null))

    private val catalog =
        ContentCatalog(
            worlds = listOf(plains, swamp, harbour),
            quests =
                listOf(
                    quest("q-w0-talk", "w0", onlyFor = setOf(Audience.PARTNER)),
                    quest("q-w0-aid", "w0", evergreen = true),
                    quest("q-w1-feed", "w1"),
                    quest("q-w1-crew", "w1", onlyFor = setOf(Audience.OLDER_SIBLING)),
                    quest("q-w1-date", "w1", minAge = 4, onlyFor = setOf(Audience.PARTNER)),
                    quest("q-w1-tummy", "w1", retired = true),
                ),
            bosses =
                listOf(
                    boss("b-w0-birth", "w0"),
                    boss("b-w1-fever", "w1"),
                    boss("b-w2-roommate", "w2", minAge = 25, onlyFor = setOf(Audience.YOUNGER_SIBLING)),
                ),
            firsts =
                listOf(
                    first("f-found-out", 1, beforeBirth = true),
                    first("f-picture", 2, beforeBirth = true),
                    first("f-smile", 3),
                    first("f-sleepover", 4, retired = true),
                ),
        )

    private fun questIDs(
        world: World,
        age: ChildAge,
        family: FamilyFacts = everyone,
    ) = UnlockRules.quests(world, catalog, age, family).map { it.id }

    @Test
    fun `given a child not born yet, when asking the age on any day, then it is before birth`() {
        val child = Child(name = "Μπέμπης", birthDay = null)
        assertFalse(child.isBorn)
        assertEquals(ChildAge.BeforeBirth, child.age(today))
        assertEquals(ChildAge.BeforeBirth, child.age(day(2040, 1, 1)))
        assertNull(child.day(atMonths = 0))
    }

    @Test
    fun `given a born child, when asking the age before, on and after the birth, then before birth, 0 and months`() {
        val child = Child(name = "Άννα", birthDay = day(2026, 3, 15))
        assertEquals(ChildAge.BeforeBirth, child.age(day(2026, 3, 14)))
        assertEquals(ChildAge.Months(0), child.age(day(2026, 3, 15)))
        assertEquals(ChildAge.Months(2), child.age(day(2026, 5, 15)))
    }

    @Test
    fun `given a child not born yet, when unlocking, then World 0 is current and the only one, with its own cards`() {
        val age = ChildAge.BeforeBirth
        assertEquals(listOf("w0"), UnlockRules.reachedWorlds(catalog, age).map { it.id })
        assertEquals("w0", UnlockRules.currentWorld(catalog, age)?.id)
        assertFalse(UnlockRules.isBeyondContent(catalog, age))
        assertEquals(listOf("q-w0-talk", "q-w0-aid"), questIDs(harbour, age))
        assertEquals(listOf("b-w0-birth"), UnlockRules.bosses(harbour, catalog, age, everyone).map { it.id })
        // World 1 lies ahead, open all the same: its own cards come too (ADR-0061 §3).
        assertTrue(UnlockRules.isAhead(swamp, age))
        assertTrue(UnlockRules.quests(swamp, catalog, age, everyone).any { it.worldID == "w1" })
    }

    @Test
    fun `given a child born today, when unlocking, then World 1 is current, only evergreen W0 cards follow`() {
        val age = ChildAge.Months(0)
        assertEquals(listOf("w0", "w1"), UnlockRules.reachedWorlds(catalog, age).map { it.id })
        assertEquals("w1", UnlockRules.currentWorld(catalog, age)?.id)
        assertEquals(listOf("q-w0-talk", "q-w0-aid"), questIDs(harbour, age))
        assertEquals(listOf("q-w1-feed", "q-w1-crew", "q-w0-aid"), questIDs(swamp, age))
    }

    @Test
    fun `given content without a world before birth, when a child is not born yet, then no world fits`() {
        val catalog = ContentCatalog(listOf(swamp, plains), emptyList(), emptyList(), emptyList())
        assertTrue(UnlockRules.isBeyondContent(catalog, ChildAge.BeforeBirth))
        assertNull(UnlockRules.currentWorld(catalog, ChildAge.BeforeBirth))
    }

    @Test
    fun `given partner cards, when the dad has no partner, then they are gone, with one, they are back`() {
        val alone = FamilyFacts(hasPartner = false, hasOlderSibling = false, hasYoungerSibling = false)
        val together = FamilyFacts(hasPartner = true, hasOlderSibling = false, hasYoungerSibling = false)
        assertEquals(listOf("q-w1-feed", "q-w0-aid"), questIDs(swamp, ChildAge.Months(5), alone))
        assertEquals(listOf("q-w1-feed", "q-w1-date", "q-w0-aid"), questIDs(swamp, ChildAge.Months(5), together))
    }

    @Test
    fun `given two children, when reading the facts, then the second has an older sibling, the first a younger`() {
        val first = Child(name = "Α", birthDay = day(2023, 1, 1))
        val second = Child(name = "Β", birthDay = day(2025, 6, 1))
        val profile = profile(listOf(first, second))
        assertTrue(FamilyFacts.of(profile, second).hasOlderSibling)
        assertFalse(FamilyFacts.of(profile, second).hasYoungerSibling)
        assertFalse(FamilyFacts.of(profile, first).hasOlderSibling)
        assertTrue(FamilyFacts.of(profile, first).hasYoungerSibling)
    }

    @Test
    fun `given twins, when reading the facts, then neither has an older or younger sibling`() {
        val one = Child(name = "Α", birthDay = day(2025, 6, 1))
        val two = Child(name = "Β", birthDay = day(2025, 6, 1))
        val facts = FamilyFacts.of(profile(listOf(one, two)), one)
        assertFalse(facts.hasOlderSibling || facts.hasYoungerSibling)
    }

    @Test
    fun `given a sibling on the way, then a three-year-old gets The New Roommate, an only child doesn't`() {
        val big = Child(name = "Α", birthDay = day(2023, 6, 1))
        val coming = Child(name = "Β", birthDay = null)
        val withSibling = FamilyFacts.of(profile(listOf(big, coming)), big)
        val alone = FamilyFacts.of(profile(listOf(big)), big)
        val comingFacts = FamilyFacts.of(profile(listOf(big, coming)), coming)
        assertEquals(
            listOf("b-w2-roommate"),
            UnlockRules.bosses(plains, catalog, ChildAge.Months(36), withSibling).map { it.id },
        )
        assertTrue(UnlockRules.bosses(plains, catalog, ChildAge.Months(36), alone).isEmpty())
        assertTrue(comingFacts.hasOlderSibling && !comingFacts.hasYoungerSibling)
    }

    @Test
    fun `given two children both not born yet, when reading the facts, then neither has an older or younger sibling`() {
        val one = Child(name = "Α", birthDay = null)
        val two = Child(name = "Β", birthDay = null)
        val profile = profile(listOf(one, two))
        for (child in listOf(one, two)) {
            val facts = FamilyFacts.of(profile, child)
            assertFalse(facts.hasOlderSibling || facts.hasYoungerSibling)
        }
    }

    @Test
    fun `given the partner answer, when reading the facts, then it is what the dad said, a new profile yes`() {
        val child = Child(name = "Α", birthDay = null)
        assertTrue(FamilyFacts.of(profile(listOf(child)), child).hasPartner)
        assertFalse(FamilyFacts.of(profile(listOf(child), hasPartner = false), child).hasPartner)
    }

    @ParameterizedTest
    @ValueSource(ints = [-1, 0, 6, 30])
    fun `given a retired quest, when reading any world at any age and family, then it is never offered`(months: Int) {
        val age = if (months < 0) ChildAge.BeforeBirth else ChildAge.Months(months)
        val quest = quest("q-w1-tummy", "w1", retired = true)
        assertFalse(UnlockRules.isOffered(quest, catalog, age, everyone))
        for (world in catalog.worlds) {
            assertFalse(quest.id in questIDs(world, age))
        }
        assertFalse("f-sleepover" in UnlockRules.firsts(catalog, age).map { it.id })
    }

    @Test
    fun `given a retired quest and first done before, when counting, then the timeline, XP and map still count them`() {
        val child = java.util.UUID.randomUUID()
        val events =
            listOf(
                event(ProgressEvent.Kind.Quest("q-w1-tummy"), child),
                event(ProgressEvent.Kind.First("f-sleepover"), child),
            )

        val progress = progress(events, catalog)

        assertEquals(2, Timeline.entries(events, catalog).size)
        assertEquals(55, progress.totalXP)
        assertEquals(1, progress.progress(swamp, catalog, child).questsDone)
    }

    @Test
    fun `given firsts, when not born, then the two before birth, after it, every first but the retired one`() {
        assertEquals(
            listOf("f-found-out", "f-picture"),
            UnlockRules.firsts(catalog, ChildAge.BeforeBirth).map { it.id },
        )
        assertEquals(
            listOf("f-found-out", "f-picture", "f-smile"),
            UnlockRules.firsts(catalog, ChildAge.Months(3)).map { it.id },
        )
    }

    @Test
    fun `given a first before birth, when asking its earliest day, then any day, another first, from the birth`() {
        val today = day(2026, 11, 25)
        val birthDay = today.addingMonths(-3)
        val born = Child(name = "Λένα", birthDay = birthDay)
        val coming = Child(name = "Ίρις", birthDay = null)
        val picture = first("f-picture", 1, beforeBirth = true)
        val smile = first("f-smile", 2)

        assertNull(UnlockRules.earliestDay(picture.isBeforeBirth, born, today))
        assertNull(UnlockRules.earliestDay(picture.isBeforeBirth, coming, today))
        assertEquals(birthDay, UnlockRules.earliestDay(smile.isBeforeBirth, born, today))
        // Never after today, so a day can always be picked: a child not born yet, or born on a day still to come.
        assertEquals(today, UnlockRules.earliestDay(smile.isBeforeBirth, coming, today))
        assertEquals(
            birthDay.addingDays(-1),
            UnlockRules.earliestDay(smile.isBeforeBirth, born, birthDay.addingDays(-1)),
        )
    }

    @Test
    fun `given a first of after the birth, when dating it, then never before the birth, unless dated earlier`() {
        val today = day(2026, 11, 25)
        val birthDay = today.addingMonths(-3)
        val born = Child(name = "Λένα", birthDay = birthDay)
        val smile = first("f-smile", 2)
        val early = birthDay.addingDays(-10)

        assertTrue(UnlockRules.canDate(smile.isBeforeBirth, birthDay, born, today))
        assertFalse(UnlockRules.canDate(smile.isBeforeBirth, birthDay.addingDays(-1), born, today))
        assertTrue(UnlockRules.canDate(first("f-picture", 1, beforeBirth = true).isBeforeBirth, early, born, today))
        assertTrue(UnlockRules.canDate(smile.isBeforeBirth, early, born, today, current = early))
        assertTrue(UnlockRules.canDate(smile.isBeforeBirth, early.addingDays(3), born, today, current = early))
        assertFalse(UnlockRules.canDate(smile.isBeforeBirth, early.addingDays(-1), born, today, current = early))
    }
}

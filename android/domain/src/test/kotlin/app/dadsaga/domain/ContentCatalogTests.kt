package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** How the catalog holds the content: what it sorts, and how an id, current or former, finds its item. */
class ContentCatalogTests {
    private val text = LocalizedText(el = "x", en = "x")

    private fun world(
        id: String,
        order: Int,
        formerIDs: List<String> = emptyList(),
    ) = World(id, order, text, text, WorldSpan.Months(min = 0, max = null), formerIDs)

    private fun quest(
        id: String,
        formerIDs: List<String> = emptyList(),
    ) = Quest(id, "w", text, text, Skill.CARE, xp = 10, minAgeMonths = 0, formerIDs = formerIDs)

    private fun first(
        id: String,
        order: Int,
    ) = FirstMoment(id, order, emoji = "", title = text, xp = 1, companionTrait = null)

    private fun hero(
        id: String,
        order: Int,
    ) = HeroClass(id, order, text, text, look = "hero")

    private fun title(
        id: String,
        order: Int,
        gearIDs: List<String> = emptyList(),
    ) = DadTitle(id, order, minCards = order, minXP = order, gearIDs = gearIDs, name = text)

    private fun gear(
        id: String,
        formerIDs: List<String> = emptyList(),
    ) = GearItem(id, Skill.CARE, look = id, title = text, formerIDs = formerIDs)

    @Test
    fun `given content out of order, when held, then worlds, firsts, heroes and titles are sorted, the rest not`() {
        val catalog =
            ContentCatalog(
                worlds = listOf(world("w2", 2), world("w1", 1)),
                quests = listOf(quest("q-b"), quest("q-a")),
                bosses = emptyList(),
                firsts = listOf(first("f2", 2), first("f1", 1)),
                heroClasses = listOf(hero("h2", 2), hero("h1", 1)),
                gear = listOf(gear("mug"), gear("cloth")),
                titles = listOf(title("t1", 1), title("t0", 0)),
            )

        assertEquals(listOf("w1", "w2"), catalog.worlds.map { it.id })
        assertEquals(listOf("f1", "f2"), catalog.firsts.map { it.id })
        assertEquals(listOf("h1", "h2"), catalog.heroClasses.map { it.id })
        assertEquals(listOf("t0", "t1"), catalog.titles.map { it.id })
        assertEquals(listOf("q-b", "q-a"), catalog.quests.map { it.id })
        assertEquals(listOf("mug", "cloth"), catalog.gear.map { it.id })
    }

    @Test
    fun `given two items of the same order, when held, then they keep the order given`() {
        val catalog =
            ContentCatalog(
                worlds = listOf(world("w-b", 1), world("w-a", 1), world("w-0", 0)),
                quests = emptyList(),
                bosses = emptyList(),
                firsts = emptyList(),
            )

        assertEquals(listOf("w-0", "w-b", "w-a"), catalog.worlds.map { it.id })
    }

    @Test
    fun `given renamed items, when looking one up by a former id, then it is found, and an unknown id finds nothing`() {
        val catalog =
            ContentCatalog(
                worlds = listOf(world("w-new", 1, formerIDs = listOf("w-old"))),
                quests = listOf(quest("q-new", formerIDs = listOf("q-older", "q-old"))),
                bosses =
                    listOf(
                        BossFight(
                            "b-new",
                            "w-new",
                            text,
                            text,
                            listOf(text),
                            text,
                            Skill.PATIENCE,
                            xp = 100,
                            minAgeMonths = 0,
                            formerIDs = listOf("b-old"),
                        ),
                    ),
                firsts = listOf(first("f-new", 1).copy(formerIDs = listOf("f-old"))),
                heroClasses = listOf(hero("h-new", 1).copy(formerIDs = listOf("h-old"))),
                gear = listOf(gear("cloth", formerIDs = listOf("rag"))),
                titles = listOf(title("t-new", 0).copy(formerIDs = listOf("t-old"))),
            )

        assertEquals("w-new", catalog.world("w-old")?.id)
        assertEquals("q-new", catalog.quest("q-older")?.id)
        assertEquals("q-new", catalog.quest("q-old")?.id)
        assertEquals("q-new", catalog.quest("q-new")?.id)
        assertEquals("b-new", catalog.boss("b-old")?.id)
        assertEquals("f-new", catalog.first("f-old")?.id)
        assertEquals("h-new", catalog.heroClass("h-old")?.id)
        assertEquals("cloth", catalog.gearItem("rag")?.id)
        assertEquals("t-new", catalog.title("t-old")?.id)
        assertNull(catalog.quest("b-old"))
        assertNull(catalog.world("nope"))
    }

    @Test
    fun `given two items sharing an id, when looking it up, then the first given wins, a former id included`() {
        val catalog =
            ContentCatalog(
                worlds = listOf(world("w2", 2, formerIDs = listOf("w")), world("w1", 1, formerIDs = listOf("w"))),
                quests = listOf(quest("q", formerIDs = listOf("first")), quest("q", formerIDs = listOf("second"))),
                bosses = emptyList(),
                firsts = emptyList(),
            )

        assertEquals(listOf("first"), catalog.quest("q")?.formerIDs)
        // The index follows the order given, not the sorted one.
        assertEquals("w2", catalog.world("w")?.id)
    }

    @Test
    fun `given a skill listed twice, when reading its curve, then it is the first, and a missing skill has none`() {
        val catalog =
            ContentCatalog(
                worlds = emptyList(),
                quests = emptyList(),
                bosses = emptyList(),
                firsts = emptyList(),
                skillCurves = listOf(SkillCurve(Skill.PLAY, 300), SkillCurve(Skill.PLAY, 500)),
            )

        assertEquals(300, catalog.curve(Skill.PLAY)?.halfGrownXP)
        assertNull(catalog.curve(Skill.CARE))
    }

    @Test
    fun `given titles bringing gear, when asking which brings an item, then its id or a former one finds the lowest`() {
        val catalog =
            ContentCatalog(
                worlds = emptyList(),
                quests = emptyList(),
                bosses = emptyList(),
                firsts = emptyList(),
                gear = listOf(gear("mug"), gear("cloth", formerIDs = listOf("rag"))),
                titles =
                    listOf(
                        title("t2", 2, gearIDs = listOf("cloth", "ghost")),
                        title("t1", 1, gearIDs = listOf("rag")),
                        title("t0", 0, gearIDs = listOf("mug")),
                    ),
            )

        assertEquals("t0", catalog.titleBringing("mug")?.id)
        assertEquals("t1", catalog.titleBringing("cloth")?.id)
        assertEquals("t1", catalog.titleBringing("rag")?.id)
        // An id no item has is still found as written.
        assertEquals("t2", catalog.titleBringing("ghost")?.id)
        assertNull(catalog.titleBringing("nope"))
    }

    @Test
    fun `given an item with a former id, when asking whether it has an id, then its own and the former one are`() {
        val item = quest("q-new", formerIDs = listOf("q-old"))

        assertTrue(item.has("q-new"))
        assertTrue(item.has("q-old"))
        assertFalse(item.has("q-other"))
    }

    @Test
    fun `given two catalogs of the same content, when compared, then they are equal`() {
        fun catalog(order: Int) =
            ContentCatalog(listOf(world("w", order)), listOf(quest("q")), emptyList(), emptyList())

        assertEquals(catalog(1), catalog(1))
        assertEquals(catalog(1).hashCode(), catalog(1).hashCode())
        assertFalse(catalog(1) == catalog(2))
    }
}

package app.dadsaga.data

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Quest
import app.dadsaga.domain.QuestTip
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** The Swift suite's cases on catalogs made in code. The contract's invalid cases cover each error on the fixture. */
class ContentValidatorTests {
    private val text = LocalizedText(el = "x", en = "x")
    private val world =
        World("w", order = 1, title = text, tagline = text, span = WorldSpan.Months(min = 0, max = null))

    private fun quest(
        xp: Int = 1,
        worldID: String = "w",
        tip: QuestTip? = null,
    ) = Quest("q", worldID, text, text, Skill.CARE, xp, minAgeMonths = 0, tip = tip)

    private fun boss(
        xp: Int = 1,
        guide: List<LocalizedText> = listOf(text),
    ) = BossFight("b", "w", text, text, guide, text, Skill.CARE, xp, minAgeMonths = 0)

    private fun first(
        id: String,
        order: Int,
        xp: Int = 1,
        formerIDs: List<String> = emptyList(),
    ) = FirstMoment(id, order, emoji = "", title = text, xp = xp, companionTrait = null, formerIDs = formerIDs)

    private fun catalog(
        worlds: List<World> = listOf(world),
        quests: List<Quest> = emptyList(),
        bosses: List<BossFight> = emptyList(),
        firsts: List<FirstMoment> = emptyList(),
        gear: List<GearItem> = emptyList(),
    ) = ContentCatalog(worlds, quests, bosses, firsts, gear = gear)

    private fun refused(catalog: ContentCatalog): ContentDataError =
        assertThrows<ContentDataError> {
            ContentValidator.validate(catalog)
        }

    @Test
    fun `given a quest pointing to a missing world, when validating, then unknownWorld is thrown`() {
        val catalog = catalog(worlds = emptyList(), quests = listOf(quest(worldID = "nope")))

        assertEquals(ContentDataError.UnknownWorld(itemID = "q", worldID = "nope"), refused(catalog))
    }

    @Test
    fun `given a quest pointing to a world's former id, when validating, then unknownWorld is thrown`() {
        val renamed = world.copy(id = "w-new", formerIDs = listOf("w"))

        assertEquals(
            ContentDataError.UnknownWorld(itemID = "q", worldID = "w"),
            refused(catalog(worlds = listOf(renamed), quests = listOf(quest()))),
        )
    }

    @Test
    fun `given a quest whose tip has no steps, when validating, then emptyTip is thrown`() {
        val catalog = catalog(quests = listOf(quest(tip = QuestTip(text, steps = emptyList()))))

        assertEquals(ContentDataError.EmptyTip("q"), refused(catalog))
    }

    /** Six are allowed: the bundled content has tips of six. */
    @Test
    fun `given a tip of seven steps, when validating, then longTip is thrown, and six are not too long`() {
        fun tipped(steps: Int) = catalog(quests = listOf(quest(tip = QuestTip(text, steps = List(steps) { text }))))

        assertEquals(ContentDataError.LongTip("q"), refused(tipped(steps = 7)))
        // Past the tip, the next thing wrong with this small catalog is that it names no look option.
        assertEquals(ContentDataError.MissingAppearanceOption("hair", "short"), refused(tipped(steps = 6)))
    }

    @Test
    fun `given a boss with no guide, when validating, then emptyGuide is thrown`() {
        assertEquals(ContentDataError.EmptyGuide("b"), refused(catalog(bosses = listOf(boss(guide = emptyList())))))
    }

    @Test
    fun `given a quest, a boss or a first with no XP, when validating, then invalidXP is thrown`() {
        assertEquals(ContentDataError.InvalidXP("q"), refused(catalog(quests = listOf(quest(xp = 0)))))
        assertEquals(ContentDataError.InvalidXP("b"), refused(catalog(bosses = listOf(boss(xp = -1)))))
        assertEquals(ContentDataError.InvalidXP("f"), refused(catalog(firsts = listOf(first("f", 1, xp = 0)))))
    }

    @Test
    fun `given worlds whose ages leave a gap, overlap, end early or don't start at 0, when validating, then refused`() {
        val rows: List<List<Pair<Int, Int?>>> =
            listOf(
                listOf(0 to 8, 10 to 23),
                listOf(0 to 8, 8 to 23),
                listOf(0 to 8, 9 to 7),
                listOf(1 to 8),
                listOf(0 to null, 9 to 23),
            )

        for (ages in rows) {
            val worlds =
                ages.mapIndexed { index, (min, max) -> World("w$index", index, text, text, WorldSpan.Months(min, max)) }

            assertEquals(
                ContentDataError.WorldAgesNotInARow("w${ages.size - 1}"),
                refused(catalog(worlds = worlds)),
                ages.toString(),
            )
        }
    }

    @Test
    fun `given worlds listed out of order, when validating their ages, then they are read by order`() {
        val worlds =
            listOf(
                World("w-late", 2, text, text, WorldSpan.Months(min = 9, max = null)),
                World("w-early", 1, text, text, WorldSpan.Months(min = 0, max = 8)),
            )

        // In a row by order: the first thing wrong is further on, that the catalog names no look option.
        assertEquals(ContentDataError.MissingAppearanceOption("hair", "short"), refused(catalog(worlds = worlds)))
    }

    @Test
    fun `given two items with the same id, when validating, then duplicateID is thrown`() {
        val catalog = catalog(worlds = emptyList(), firsts = listOf(first("dup", 1), first("dup", 2)))

        assertEquals(ContentDataError.DuplicateID("dup"), refused(catalog))
    }

    @Test
    fun `given a renamed first whose former id is another first's id, when validating, then duplicateID is thrown`() {
        val firsts = listOf(first("f-smile", 1), first("f-grin", 2, formerIDs = listOf("f-smile")))

        assertEquals(ContentDataError.DuplicateID("f-smile"), refused(catalog(worlds = emptyList(), firsts = firsts)))
    }

    @Test
    fun `given one former id listed by two items, when validating, then duplicateID is thrown`() {
        val gear =
            listOf(
                GearItem("mug", Skill.CARE, look = "mug", title = text, formerIDs = listOf("cup")),
                GearItem("flask", Skill.CARE, look = "mug", title = text, formerIDs = listOf("cup")),
            )

        assertEquals(ContentDataError.DuplicateID("cup"), refused(catalog(worlds = emptyList(), gear = gear)))
    }
}

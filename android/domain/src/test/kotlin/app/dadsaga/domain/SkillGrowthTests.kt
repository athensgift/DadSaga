package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.util.UUID

/**
 * The Swift core's `SkillGrowthTests`: how much each skill has grown, `xp / (xp + halfGrownXP)`, from the entries
 * alone, never full (ADR-0059 §2).
 */
class SkillGrowthTests {
    private val child = UUID.randomUUID()
    private val catalog =
        ContentCatalog(
            worlds = listOf(World("w1", order = 1, title = text, tagline = text, span = WorldSpan.Months(0, 24))),
            quests = listOf(quest("q", world = "w1").copy(skill = Skill.PATIENCE, xp = 100)),
            bosses = listOf(boss("b").copy(guide = emptyList(), xp = 400)),
            firsts = listOf(first("f", order = 1).copy(xp = 50)),
            skillCurves = Skill.entries.map { SkillCurve(it, halfGrownXP = 400) },
        )

    private fun growth(events: List<ProgressEvent>): List<SkillGrowth> =
        SkillGrowth.all(progress(events, catalog), catalog)

    private fun growth(vararg kinds: ProgressEvent.Kind): List<SkillGrowth> = growth(kinds.map { event(it, child) })

    @Test
    fun `given no entries, when growing, then all four skills are there in their fixed order, none grown`() {
        val growth = growth()

        assertEquals(listOf(Skill.CARE, Skill.PLAY, Skill.PATIENCE, Skill.RESILIENCE), growth.map { it.skill })
        assertTrue(growth.all { it.value == 0.0 })
    }

    @ParameterizedTest
    @CsvSource("0, 0.0", "400, 0.5", "1200, 0.75", "100, 0.2")
    fun `given a skill's XP, when growing, then half grown at halfGrownXP, three quarters at three times, never full`(
        xp: Int,
        value: Double,
    ) {
        val growth = SkillGrowth.of(Skill.CARE, xp, SkillCurve(Skill.CARE, halfGrownXP = 400))

        assertEquals(value, growth.value, 0.000_001)
    }

    @Test
    fun `given ever more XP, when growing, then each card raises it and it never reaches 1`() {
        val curve = SkillCurve(Skill.PLAY, halfGrownXP = 400)

        val values = listOf(30, 60, 1000, 100_000, 10_000_000).map { SkillGrowth.of(Skill.PLAY, it, curve).value }

        assertEquals(values.sorted(), values)
        assertEquals(values.size, values.toSet().size)
        assertTrue(values.all { it < 1 })
    }

    @Test
    fun `given a boss and a quest, when growing, then each grows its own skill, in place, and the rest stay at 0`() {
        val growth = growth(ProgressEvent.Kind.Boss("b"), ProgressEvent.Kind.Quest("q"))

        assertEquals(listOf(Skill.CARE, Skill.PLAY, Skill.PATIENCE, Skill.RESILIENCE), growth.map { it.skill })
        assertEquals(listOf(0.5, 0.0, 0.2, 0.0), growth.map { it.value })
    }

    @Test
    fun `given a first, when growing, then no skill grows, a first has none`() {
        assertTrue(growth(ProgressEvent.Kind.First("f")).all { it.value == 0.0 })
    }

    @Test
    fun `given a quest and a boss, when the quest's entry is removed, then its skill is back where it was`() {
        val quest = event(ProgressEvent.Kind.Quest("q"), child)
        val boss = event(ProgressEvent.Kind.Boss("b"), child)

        val before = growth(listOf(quest, boss))
        val after = growth(listOf(quest, boss).filter { it.id != quest.id })

        assertEquals(0.2, before[2].value)
        assertEquals(0.0, after[2].value)
        assertEquals(before[0], after[0])
    }

    @Test
    fun `given content without a curve for a skill, when growing, then it doesn't grow rather than fail`() {
        assertEquals(0.0, SkillGrowth.of(Skill.CARE, 500, null).value)
    }
}

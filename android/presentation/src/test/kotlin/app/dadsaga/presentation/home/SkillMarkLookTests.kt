package app.dadsaga.presentation.home

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.sqrt

/**
 * How a skill's mark is drawn: its symbol fills from its own bottom with every card and never to its top, and never
 * changes size (ADR-0059 §2). iOS's "SkillMarkLook".
 */
class SkillMarkLookTests {
    @Test
    fun `given a skill not grown yet, when drawn, then nothing is coloured in`() {
        assertEquals(0.0, SkillMarkLook(0.0).fillLevel)
    }

    @Test
    fun `given ever more growth, when drawn, then the colour stands higher each time and never reaches the top`() {
        val levels = listOf(0.0, 0.05, 0.2, 0.5, 0.75, 0.999, 1.0).map { SkillMarkLook(it).fillLevel }

        levels.zipWithNext().forEach { (lower, higher) -> assertTrue(higher > lower) }
        assertTrue(levels.all { it <= SkillMarkLook.HIGHEST_LEVEL })
        assertTrue(SkillMarkLook.HIGHEST_LEVEL < 0.9)
    }

    @Test
    fun `given one quest of 20 XP on a curve half grown at 150, then the colour is clearly in the symbol`() {
        val oneCard = SkillMarkLook(20.0 / 170.0)

        assertTrue(oneCard.fillLevel > 0.3)
        assertTrue(oneCard.fillLevel < 0.4)
        assertTrue(SkillMarkLook(0.001).fillLevel >= SkillMarkLook.LOWEST_LEVEL)
    }

    @Test
    fun `given a second and a third quest, when drawn, then each raises the colour by a step the eye can see`() {
        val levels = listOf(20.0, 40.0, 60.0).map { SkillMarkLook(it / (it + 150)).fillLevel }

        levels.zipWithNext().forEach { (lower, higher) -> assertTrue(higher - lower > 0.04) }
    }

    @Test
    fun `given a symbol's square, when drawn in its circle, then even its corners stay well inside`() {
        assertTrue(SkillMarkLook.SYMBOL_SCALE * sqrt(2.0) < 0.8)
    }

    @Test
    fun `given a growth out of range, when drawn, then it is held between 0 and 1`() {
        assertEquals(SkillMarkLook(0.0), SkillMarkLook(-1.0))
        assertEquals(1.0, SkillMarkLook(3.0).growth)
    }
}

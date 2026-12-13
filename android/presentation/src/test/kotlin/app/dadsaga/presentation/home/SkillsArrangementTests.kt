package app.dadsaga.presentation.home

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * How the dad's four skills stand (ADR-0059 §2, ADR-0098 §7): iOS's `ViewThatFits`, a row, then two by two, then one
 * column.
 */
class SkillsArrangementTests {
    private val marks = listOf(60f, 50f, 70f, 80f)
    private val row = 8f
    private val grid = 24f

    @Test
    fun `given four shares as wide as the widest mark and their spacing, when arranged, then they stand in a row`() {
        assertEquals(SkillsArrangement.ROW, skillsArrangement(marks, row, grid, 4 * 80f + 3 * row))
    }

    @Test
    fun `given room for the marks' own widths but not four equal shares, when arranged, then they stand two by two`() {
        assertEquals(SkillsArrangement.TWO_BY_TWO, skillsArrangement(marks, row, grid, 4 * 80f + 3 * row - 1))
        assertEquals(SkillsArrangement.TWO_BY_TWO, skillsArrangement(marks, row, grid, 260f + 3 * row))
    }

    @Test
    fun `given two columns, when arranged, then each is as wide as its widest mark, the grid's spacing between`() {
        // The first column holds 60 and 70, the second 50 and 80.
        val twoByTwo = 70f + 80f + grid

        assertEquals(SkillsArrangement.TWO_BY_TWO, skillsArrangement(marks, row, grid, twoByTwo))
        assertEquals(SkillsArrangement.COLUMN, skillsArrangement(marks, row, grid, twoByTwo - 1))
    }

    @Test
    fun `given no room even for two by two, when arranged, then they stand in one column`() {
        assertEquals(SkillsArrangement.COLUMN, skillsArrangement(marks, row, grid, 100f))
    }
}

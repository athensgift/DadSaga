package app.dadsaga.presentation.onboarding

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The hero grid's columns (ADR-0097 §8, §13): as many cards as fit, the spacing counted, at least one. */
class HeroColumnsTests {
    private val minimum = 150.dp
    private val spacing = 16.dp

    @Test
    fun `given a width below the minimum, when counting, then there is one column`() {
        assertEquals(1, heroColumns(120.dp, minimum, spacing))
    }

    @Test
    fun `given a phone, when counting, then there are two columns`() {
        // A 411 dp phone less the content's padding.
        assertEquals(2, heroColumns(379.dp, minimum, spacing))
    }

    @Test
    fun `given a wider window, when counting, then there are more`() {
        assertEquals(4, heroColumns(700.dp, minimum, spacing))
    }

    @Test
    fun `given two cards that fit only without the spacing, when counting, then there is one column`() {
        assertEquals(1, heroColumns(310.dp, minimum, spacing))
        assertEquals(2, heroColumns(316.dp, minimum, spacing))
    }

    @Test
    fun `given no width, when counting, then there is still one column`() {
        assertEquals(1, heroColumns(0.dp, minimum, spacing))
    }

    @Test
    fun `given a larger minimum at a large font, when counting a phone, then there is one column`() {
        assertEquals(1, heroColumns(379.dp, 300.dp, spacing))
    }
}

package app.dadsaga.presentation.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.heroart.ChildAvatarDefaults
import app.dadsaga.heroart.HeroAvatarDefaults
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The dad's height on home's stage (ADR-0098 §7): iOS's `FamilyStage.heroSize(fitting:)`. */
class FamilyStageSizeTests {
    private val atMost = 210.dp

    /** The width the dad of [hero] height and [children] children take, overlaps counted. */
    private fun widthOf(
        hero: Dp,
        children: Int,
    ): Float =
        hero.value *
            (
                HeroAvatarDefaults.ASPECT_RATIO +
                    children * (
                        FamilyStageSize.CHILD_SCALE * ChildAvatarDefaults.ASPECT_RATIO -
                            FamilyStageSize.OVERLAP
                    )
            ).toFloat()

    @Test
    fun `given a wide window, when sized, then the dad is at most 210 dp`() {
        (0..4).forEach { children ->
            assertEquals(atMost, FamilyStageSize.heroSize(2_000.dp, children, atMost))
        }
    }

    @Test
    fun `given one to four children on a narrow phone, when sized, then the family is exactly as wide as the width`() {
        val width = 200.dp
        (1..4).forEach { children ->
            val hero = FamilyStageSize.heroSize(width, children, atMost)
            assertTrue(hero < atMost)
            assertEquals(width.value, widthOf(hero, children), 0.01f)
        }
    }

    @Test
    fun `given more children, when sized for the same width, then the dad is smaller`() {
        val sizes = (0..4).map { FamilyStageSize.heroSize(320.dp, it, atMost) }

        sizes.zipWithNext().forEach { (fewer, more) -> assertTrue(more <= fewer) }
        assertTrue(sizes.last() < sizes.first())
    }

    @Test
    fun `given the dad alone, when sized, then only his own width counts`() {
        val hero = FamilyStageSize.heroSize(100.dp, 0, atMost)

        assertEquals(100f / HeroAvatarDefaults.ASPECT_RATIO.toFloat(), hero.value, 0.01f)
    }

    @Test
    fun `given one to four children, when split, then the first half rounded down stands on the dad's left`() {
        assertEquals(listOf(0, 1, 1, 2), (1..4).map(FamilyStageSize::leftCount))
    }
}

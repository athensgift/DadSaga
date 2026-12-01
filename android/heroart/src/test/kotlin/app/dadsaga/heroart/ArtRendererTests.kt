package app.dadsaga.heroart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.dadsaga.heroart.art.ArtBounds
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtEffect
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtTransform
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.solid
import app.dadsaga.heroart.art.toMatrix
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** What the Compose renderer computes before it draws: its matrix and the effects' layer bounds (ADR-0093 §5). */
class ArtRendererTests {
    private val leaf = shape("leaf", ArtShape.Rectangle, 10.0, 4.0, solid(ink(HeroInk.INK)))

    @Test
    fun givenANodeScaledTurnedAndOffset_whenItsMatrixMapsAPoint_thenItLandsWhereArtTransformPutsIt() {
        val node =
            leaf.copy(
                scale = ArtScale(1.5, 0.5, ArtVector(1.0, 2.0)),
                rotation = degrees(30.0, x = -3.0, y = 4.0),
                offset = ArtVector(7.0, -2.0),
            )
        val point = ArtVector(2.5, -1.25)
        val expected = ArtTransform.of(node).apply(point)
        val mapped = ArtTransform.of(node).toMatrix().map(Offset(point.x.toFloat(), point.y.toFloat()))
        assertEquals(expected.x.toFloat(), mapped.x, EPSILON)
        assertEquals(expected.y.toFloat(), mapped.y, EPSILON)
    }

    @Test
    fun givenAFilledLeaf_whenBounded_thenItIsItsFrameAndAUnitOfSlack() {
        assertEquals(Rect(-6f, -3f, 6f, 3f), ArtBounds.of(leaf))
    }

    @Test
    fun givenAGroupWithATurnedAndOutlinedChild_whenBounded_thenTheChildsTurnedFrameAndOutlineAreIn() {
        val turned =
            leaf.copy(
                rotation = degrees(90.0),
                offset = ArtVector(20.0, 0.0),
                effects = listOf(ArtEffect.Outline(1.0, ink(HeroInk.INK))),
            )
        val bounds = ArtBounds.of(group("group", listOf(turned)))
        // The 12 × 6 slack frame turned a quarter is 6 × 12, then the outline's unit on each side.
        assertEquals(16f, bounds.left, EPSILON)
        assertEquals(-7f, bounds.top, EPSILON)
        assertEquals(24f, bounds.right, EPSILON)
        assertEquals(7f, bounds.bottom, EPSILON)
    }

    @Test
    fun givenAGlow_whenItsMarginIsTaken_thenItReachesFourAndAHalfRadii() {
        val effects = listOf(ArtEffect.Outline(0.7, ink(HeroInk.INK)), ArtEffect.Glow(ink(HeroInk.GOLD), 2.0))
        assertEquals(9.7f, ArtBounds.margin(effects), EPSILON)
    }

    @Test
    fun givenAnEmptyGroup_whenBounded_thenItIsEmpty() {
        assertEquals(Rect.Zero, ArtBounds.of(ArtNode("empty", ArtContent.Group(emptyList()))))
    }

    private companion object {
        const val EPSILON = 1e-4f
    }
}

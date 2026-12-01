package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtTransform
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.solid
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/** The one transform the renderer and the tests place a node with (`contract/README.md`, "What a node means"). */
class ArtTransformTests {
    private fun leaf(
        x: Double = 0.0,
        y: Double = 0.0,
        rotation: Double? = null,
        rotationPivot: ArtVector = ArtVector.ZERO,
        scale: ArtScale? = null,
    ): ArtNode =
        shape(
            "leaf",
            ArtShape.Rectangle,
            10.0,
            10.0,
            solid(ink(HeroInk.INK)),
            x = x,
            y = y,
            rotation = rotation?.let { degrees(it, rotationPivot.x, rotationPivot.y) },
            scale = scale,
        )

    private fun assertClose(
        expected: ArtVector,
        actual: ArtVector,
    ) {
        assertTrue(abs(expected.x - actual.x) < 1e-9 && abs(expected.y - actual.y) < 1e-9, "$expected ≠ $actual")
    }

    @Test
    fun `given plus 90 degrees about the centre, when placing the point below it, then it goes left, clockwise`() {
        assertClose(ArtVector(-16.0, 0.0), ArtTransform.of(leaf(rotation = 90.0)).apply(ArtVector(0.0, 16.0)))
    }

    @Test
    fun `given a rotation and a scale about pivots, when placing the pivots, then each stays put`() {
        val rotationPivot = ArtVector(0.0, -16.0)
        val scalePivot = ArtVector(0.0, -4.5)

        assertClose(
            rotationPivot,
            ArtTransform.of(leaf(rotation = 37.0, rotationPivot = rotationPivot)).apply(rotationPivot),
        )
        assertClose(scalePivot, ArtTransform.of(leaf(scale = ArtScale(0.62, 0.62, scalePivot))).apply(scalePivot))
    }

    @Test
    fun `given a scale, a rotation and an offset, when placing a point, then they apply in that order`() {
        val node = leaf(x = 5.0, y = 7.0, rotation = 90.0, scale = ArtScale(2.0, 3.0))

        // (1, 1) scaled to (2, 3), turned to (−3, 2), moved to (2, 9).
        assertClose(ArtVector(2.0, 9.0), ArtTransform.of(node).apply(ArtVector(1.0, 1.0)))
    }

    @Test
    fun `given the arm at 150 degrees about its shoulder, when placing the hand, then it is above the shoulder`() {
        val shoulder = ArtVector(0.0, -16.0)
        val arm = leaf(rotation = 150.0, rotationPivot = shoulder)
        val hand = ArtTransform.of(arm).apply(ArtVector(0.0, 11.0))

        assertTrue(hand.y < shoulder.y, "hand $hand, shoulder $shoulder")
    }

    @Test
    fun `given no transform, when placing a point, then it is the same point`() {
        assertEquals(ArtVector(3.0, -4.0), ArtTransform.of(leaf()).apply(ArtVector(3.0, -4.0)))
    }
}

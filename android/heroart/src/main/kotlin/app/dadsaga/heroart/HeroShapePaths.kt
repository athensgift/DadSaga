package app.dadsaga.heroart

import app.dadsaga.designsystem.ShapePathElement
import app.dadsaga.designsystem.ShapePathElement.Close
import app.dadsaga.designsystem.ShapePathElement.Cubic
import app.dadsaga.designsystem.ShapePathElement.Line
import app.dadsaga.designsystem.ShapePathElement.Move
import app.dadsaga.designsystem.ShapePathElement.Quad
import app.dadsaga.designsystem.ShapePoint
import app.dadsaga.designsystem.ShapeRect
import app.dadsaga.designsystem.Sparkle
import app.dadsaga.heroart.art.ArtShape

/**
 * The custom shapes' outlines in `Double`, in the rectangle they fill: iOS's `HeroShapePaths`, which
 * `contract/hero-art/geometry/shapes.json` records (ADR-0093 §4). Each sum keeps Swift's order.
 */
@Suppress("MagicNumber") // iOS's proportions, verbatim; the golden checks each.
internal object HeroShapePaths {
    /** The outline of a custom shape, or `null` for the shapes the renderer draws itself. */
    fun elements(
        shape: ArtShape,
        rect: ShapeRect,
    ): List<ShapePathElement>? =
        when (shape) {
            is ArtShape.Trapezoid -> trapezoid(shape.topRatio, rect)

            ArtShape.Shield -> shield(rect)

            ArtShape.CrestLetter -> crestLetter(rect)

            is ArtShape.Mouth -> mouth(shape.openness, rect)

            ArtShape.Sparkle -> Sparkle.elements(rect)

            ArtShape.Rectangle, is ArtShape.RoundedRectangle, is ArtShape.UnevenRoundedRectangle, ArtShape.Capsule,
            ArtShape.Ellipse, ArtShape.Circle, ArtShape.TopHalfEllipse, ArtShape.BottomHalfEllipse,
            -> null
        }

    /** A symmetric trapezoid. [topRatio] is the top edge's width relative to the bottom: 0 gives a triangle. */
    fun trapezoid(
        topRatio: Double,
        rect: ShapeRect,
    ): List<ShapePathElement> {
        val inset = rect.width * (1 - topRatio) / 2
        return listOf(
            Move(ShapePoint(rect.minX + inset, rect.minY)),
            Line(ShapePoint(rect.maxX - inset, rect.minY)),
            Line(ShapePoint(rect.maxX, rect.maxY)),
            Line(ShapePoint(rect.minX, rect.maxY)),
            Close,
        )
    }

    /**
     * A crest: flat top, sides curving into a point at the bottom. The controls are at `maxY * 0.8`, not 0.8 of the
     * way down: the same thing only in a rectangle at the origin.
     */
    fun shield(rect: ShapeRect): List<ShapePathElement> =
        listOf(
            Move(ShapePoint(rect.minX, rect.minY)),
            Line(ShapePoint(rect.maxX, rect.minY)),
            Quad(end = ShapePoint(rect.midX, rect.maxY), control = ShapePoint(rect.maxX, rect.maxY * 0.8)),
            Quad(end = ShapePoint(rect.minX, rect.minY), control = ShapePoint(rect.minX, rect.maxY * 0.8)),
            Close,
        )

    /** The "D" on Super Dad's crest: a straight back and a round belly. */
    fun crestLetter(rect: ShapeRect): List<ShapePathElement> {
        val bend = rect.minX + rect.width * 0.4
        return listOf(
            Move(ShapePoint(rect.minX, rect.minY)),
            Line(ShapePoint(bend, rect.minY)),
            Cubic(
                end = ShapePoint(bend, rect.maxY),
                control1 = ShapePoint(rect.maxX + rect.width * 0.15, rect.minY),
                control2 = ShapePoint(rect.maxX + rect.width * 0.15, rect.maxY),
            ),
            Line(ShapePoint(rect.minX, rect.maxY)),
            Close,
        )
    }

    /** The mouth as one shape, so it can morph: a thin smile at [openness] 0, a wide open grin at 1. */
    fun mouth(
        openness: Double,
        rect: ShapeRect,
    ): List<ShapePathElement> {
        val upperDip = 4 * (1 - openness)
        val lowerDip = 8 + 9 * openness
        return listOf(
            Move(ShapePoint(rect.minX, rect.minY)),
            Quad(end = ShapePoint(rect.maxX, rect.minY), control = ShapePoint(rect.midX, rect.minY + upperDip)),
            Quad(end = ShapePoint(rect.minX, rect.minY), control = ShapePoint(rect.midX, rect.minY + lowerDip)),
            Close,
        )
    }
}

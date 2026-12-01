package app.dadsaga.designsystem

/**
 * A shape's outline as plain `Double` maths, iOS's `ShapePathElement` (ADR-0093 §4): the hero art's custom shapes and
 * [Sparkle] compute these, `contract/hero-art/geometry/shapes.json` pins them to the bit, and only drawing rounds them
 * to `Float`. Swift's order: the end point, then the controls. Compose takes the controls first, `quadraticTo(control,
 * end)` and `cubicTo(control1, control2, end)`.
 */
sealed interface ShapePathElement {
    data class Move(
        val point: ShapePoint,
    ) : ShapePathElement

    data class Line(
        val point: ShapePoint,
    ) : ShapePathElement

    data class Quad(
        val end: ShapePoint,
        val control: ShapePoint,
    ) : ShapePathElement

    data class Cubic(
        val end: ShapePoint,
        val control1: ShapePoint,
        val control2: ShapePoint,
    ) : ShapePathElement

    data object Close : ShapePathElement
}

data class ShapePoint(
    val x: Double,
    val y: Double,
)

/** The rectangle a shape fills. [maxX] is `x + width` and [midX] is `x + width / 2`, and likewise down, as iOS's. */
data class ShapeRect(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
) {
    val minX: Double get() = x
    val minY: Double get() = y
    val maxX: Double get() = x + width
    val maxY: Double get() = y + height
    val midX: Double get() = x + width / 2
    val midY: Double get() = y + height / 2
}

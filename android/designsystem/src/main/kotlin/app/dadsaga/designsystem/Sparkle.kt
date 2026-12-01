package app.dadsaga.designsystem

/** A four-pointed sparkle, for celebrations and legendary items: iOS's `Sparkle`. */
object Sparkle {
    /** How far the sides curve in, against the radius. */
    private const val PINCH = 0.28

    /** The outline in `Double`, as the hero art's contract records it (ADR-0093 §4). */
    fun elements(rect: ShapeRect): List<ShapePathElement> {
        val midX = rect.midX
        val midY = rect.midY
        val rad = minOf(rect.width, rect.height) / 2
        val pinch = rad * PINCH
        return listOf(
            ShapePathElement.Move(ShapePoint(midX, midY - rad)),
            ShapePathElement.Quad(end = ShapePoint(midX + rad, midY), control = ShapePoint(midX + pinch, midY - pinch)),
            ShapePathElement.Quad(end = ShapePoint(midX, midY + rad), control = ShapePoint(midX + pinch, midY + pinch)),
            ShapePathElement.Quad(end = ShapePoint(midX - rad, midY), control = ShapePoint(midX - pinch, midY + pinch)),
            ShapePathElement.Quad(end = ShapePoint(midX, midY - rad), control = ShapePoint(midX - pinch, midY - pinch)),
        )
    }
}

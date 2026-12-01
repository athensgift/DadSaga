package app.dadsaga.designsystem

import androidx.compose.ui.graphics.Path

/**
 * The outline as a Compose [Path], where the `Double`s first become `Float`s (ADR-0093 §5). Compose takes the controls
 * before the end point, where [ShapePathElement] keeps Swift's order.
 */
fun List<ShapePathElement>.toComposePath(): Path {
    val path = Path()
    for (element in this) {
        when (element) {
            is ShapePathElement.Move -> {
                path.moveTo(element.point.x.toFloat(), element.point.y.toFloat())
            }

            is ShapePathElement.Line -> {
                path.lineTo(element.point.x.toFloat(), element.point.y.toFloat())
            }

            is ShapePathElement.Quad -> {
                path.quadraticTo(
                    element.control.x.toFloat(),
                    element.control.y.toFloat(),
                    element.end.x.toFloat(),
                    element.end.y.toFloat(),
                )
            }

            is ShapePathElement.Cubic -> {
                path.cubicTo(
                    element.control1.x.toFloat(),
                    element.control1.y.toFloat(),
                    element.control2.x.toFloat(),
                    element.control2.y.toFloat(),
                    element.end.x.toFloat(),
                    element.end.y.toFloat(),
                )
            }

            ShapePathElement.Close -> {
                path.close()
            }
        }
    }
    return path
}

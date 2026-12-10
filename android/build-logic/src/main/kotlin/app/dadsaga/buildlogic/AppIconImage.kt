package app.dadsaga.buildlogic

import java.awt.BasicStroke
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.Ellipse2D
import java.awt.geom.QuadCurve2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage

/**
 * The icon as one picture, for Google Play's listing (`docs/play/listing/README.md`): the full square, since Play
 * rounds the corners and adds the shadow itself.
 */
object AppIconImage {
    /** Play's size, in pixels. */
    const val PLAY_SIZE = 512

    fun draw(
        icon: AppIcon,
        size: Int = PLAY_SIZE,
    ): BufferedImage {
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        val scale = size.toDouble() / AppIcon.SIZE
        graphics.scale(scale, scale)
        graphics.paint = GradientPaint(0f, 0f, Color(icon.top), 0f, AppIcon.SIZE.toFloat(), Color(icon.bottom))
        graphics.fillRect(0, 0, AppIcon.SIZE, AppIcon.SIZE)
        icon.parts.forEach { part ->
            graphics.paint = Color(part.rgb)
            graphics.fill(outline(part.shape))
        }
        graphics.dispose()
        return image
    }

    /** What the shape covers, a line's thickness and round ends included. */
    fun outline(shape: IconShape): Shape =
        when (shape) {
            is IconShape.Circle -> {
                Ellipse2D.Double(shape.x - shape.radius, shape.y - shape.radius, 2 * shape.radius, 2 * shape.radius)
            }

            is IconShape.RoundedRectangle -> {
                RoundRectangle2D.Double(
                    shape.x,
                    shape.y,
                    shape.width,
                    shape.height,
                    2 * shape.radius,
                    2 * shape.radius,
                )
            }

            is IconShape.Line -> {
                BasicStroke(shape.width.toFloat(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(
                    QuadCurve2D.Double(
                        shape.from.first,
                        shape.from.second,
                        shape.control.first,
                        shape.control.second,
                        shape.to.first,
                        shape.to.second,
                    ),
                )
            }
        }
}

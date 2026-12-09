package app.dadsaga.heroart.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import app.dadsaga.designsystem.ShapeRect
import app.dadsaga.designsystem.toComposePath
import app.dadsaga.heroart.HeroShapePaths
import kotlin.math.max
import kotlin.math.min

/** A leaf's shape with its paint, filling its frame centred on the origin, clipped and faded (ADR-0093 §2). */
internal fun DrawScope.drawLeaf(
    leaf: ArtContent.Shape,
    clip: ArtClip?,
    opacity: Float,
    color: (ArtColor) -> Color,
) {
    val frame = frameOf(leaf.size)
    val draw: DrawScope.() -> Unit = {
        val paint = leaf.paint
        val path =
            if (paint is ArtPaint.StrokeBorder && leaf.shape.isInsettable) {
                val inset = paint.stroke.width / 2
                shapePath(leaf.shape, frame.deflate(inset.toFloat()), isFilled = false, radiusInset = inset)
            } else {
                shapePath(leaf.shape, frame, isFilled = paint is ArtPaint.Fill)
            }
        drawPath(path, brush(paint, frame, color), alpha = opacity, style = style(paint))
    }
    when (clip) {
        null -> {
            draw()
        }

        is ArtClip.Rect -> {
            clipRect(
                left = frame.left + clip.x.toFloat(),
                top = frame.top + clip.y.toFloat(),
                right = frame.left + (clip.x + clip.width).toFloat(),
                bottom = frame.top + (clip.y + clip.height).toFloat(),
                block = draw,
            )
        }

        is ArtClip.Shape -> {
            clipPath(shapePath(clip.shape, frame, isFilled = true), block = draw)
        }
    }
}

/** A frame of [size] centred on the origin. */
internal fun frameOf(size: ArtSize): Rect {
    val width = size.width.toFloat()
    val height = size.height.toFloat()
    return Rect(-width / 2, -height / 2, width / 2, height / 2)
}

/** SwiftUI's `InsettableShape`s: a strokeBorder insets them; the rest it strokes as they are. */
private val ArtShape.isInsettable: Boolean
    get() =
        when (this) {
            ArtShape.Rectangle, is ArtShape.RoundedRectangle, is ArtShape.UnevenRoundedRectangle, ArtShape.Capsule,
            ArtShape.Ellipse, ArtShape.Circle,
            -> true

            is ArtShape.EllipseArc, is ArtShape.Trapezoid, ArtShape.Shield,
            ArtShape.CrestLetter, is ArtShape.Mouth, ArtShape.Sparkle,
            -> false
        }

/**
 * [shape] filling [rect]. Corners are circular, never over half the shorter side; a strokeBorder's lose [radiusInset],
 * never going below 0.
 */
private fun shapePath(
    shape: ArtShape,
    rect: Rect,
    isFilled: Boolean,
    radiusInset: Double = 0.0,
): Path {
    val path = Path()
    val half = min(rect.width, rect.height) / 2

    fun corner(radius: Double) = CornerRadius(min(max((radius - radiusInset).toFloat(), 0f), half))
    when (shape) {
        ArtShape.Rectangle -> {
            path.addRect(rect)
        }

        is ArtShape.RoundedRectangle -> {
            path.addRoundRect(RoundRect(rect, corner(shape.cornerRadius)))
        }

        is ArtShape.UnevenRoundedRectangle -> {
            path.addRoundRect(
                RoundRect(
                    rect,
                    topLeft = corner(shape.topLeading),
                    topRight = corner(shape.topTrailing),
                    bottomRight = corner(shape.bottomTrailing),
                    bottomLeft = corner(shape.bottomLeading),
                ),
            )
        }

        ArtShape.Capsule -> {
            path.addRoundRect(RoundRect(rect, CornerRadius(half)))
        }

        ArtShape.Ellipse -> {
            path.addOval(rect)
        }

        ArtShape.Circle -> {
            path.addOval(Rect(rect.center, half))
        }

        // Filled, its chord closes it; stroked, it stays open, as iOS's trimmed ellipse.
        is ArtShape.EllipseArc -> {
            path.addArc(rect, (shape.start * FULL_TURN).toFloat(), ((shape.end - shape.start) * FULL_TURN).toFloat())
            if (isFilled) path.close()
        }

        is ArtShape.Trapezoid, ArtShape.Shield, ArtShape.CrestLetter, is ArtShape.Mouth, ArtShape.Sparkle -> {
            return HeroShapePaths
                .elements(
                    shape,
                    ShapeRect(rect.left.toDouble(), rect.top.toDouble(), rect.width.toDouble(), rect.height.toDouble()),
                ).orEmpty()
                .toComposePath()
        }
    }
    return path
}

/** A fill's colour or its vertical gradient over the leaf's whole frame, or a stroke's colour. */
private fun brush(
    paint: ArtPaint,
    frame: Rect,
    color: (ArtColor) -> Color,
): Brush =
    when (paint) {
        is ArtPaint.Fill -> {
            when (val fill = paint.fill) {
                is ArtFill.Solid -> {
                    SolidColor(color(fill.color))
                }

                is ArtFill.Gradient -> {
                    Brush.verticalGradient(
                        listOf(color(fill.top), color(fill.bottom)),
                        startY = frame.top,
                        endY = frame.bottom,
                    )
                }
            }
        }

        is ArtPaint.Stroke -> {
            SolidColor(color(paint.color))
        }

        is ArtPaint.StrokeBorder -> {
            SolidColor(color(paint.color))
        }
    }

private fun style(paint: ArtPaint): DrawStyle =
    when (paint) {
        is ArtPaint.Fill -> Fill
        is ArtPaint.Stroke -> paint.stroke.compose
        is ArtPaint.StrokeBorder -> paint.stroke.compose
    }

/**
 * The dash's intervals as drawn: in design units, as the stroke's width, since the leaf is drawn in the root's scaled
 * frame and Skia dashes the path before the canvas's matrix maps it; null for a solid line.
 */
internal fun ArtStroke.dashIntervals(): FloatArray? =
    if (dash.isEmpty()) {
        null
    } else {
        FloatArray(dash.size) {
            dash[it].toFloat()
        }
    }

/** Core Graphics' miter limit, 10, where Compose's default is 4. A dash starts at the outline's start, as iOS's. */
private val ArtStroke.compose: Stroke
    get() =
        Stroke(
            width = width.toFloat(),
            miter = MITER_LIMIT,
            pathEffect = dashIntervals()?.let { PathEffect.dashPathEffect(it) },
            cap =
                when (cap) {
                    ArtStroke.Cap.BUTT -> StrokeCap.Butt
                    ArtStroke.Cap.ROUND -> StrokeCap.Round
                    ArtStroke.Cap.SQUARE -> StrokeCap.Square
                },
            join =
                when (join) {
                    ArtStroke.Join.MITER -> StrokeJoin.Miter
                    ArtStroke.Join.ROUND -> StrokeJoin.Round
                    ArtStroke.Join.BEVEL -> StrokeJoin.Bevel
                },
        )

private const val FULL_TURN = 360.0
private const val MITER_LIMIT = 10f

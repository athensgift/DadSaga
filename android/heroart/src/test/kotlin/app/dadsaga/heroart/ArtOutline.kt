package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtClip
import app.dadsaga.heroart.art.ArtColor
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtFill
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtTransform
import app.dadsaga.heroart.art.ArtVector
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// What a leaf paints and where, for the rules of ADR-0131 (iOS's test helpers of the same names).

/** The hair tone a leaf is painted with, filled (a gradient's top) or stroked. */
internal val ArtNode.hairTone: HairTone?
    get() {
        val color =
            when (val paint = (content as? ArtContent.Shape)?.paint) {
                is ArtPaint.Fill -> {
                    when (val fill = paint.fill) {
                        is ArtFill.Solid -> fill.color
                        is ArtFill.Gradient -> fill.top
                    }
                }

                is ArtPaint.Stroke -> {
                    paint.color
                }

                is ArtPaint.StrokeBorder -> {
                    paint.color
                }

                null -> {
                    null
                }
            }
        return (color?.ref as? ArtColor.Ref.Hair)?.tone
    }

/** Points of a leaf's outline, clipped, turned about its pivot and placed from its parent's centre. */
internal val ArtNode.outline: List<ArtVector>
    get() {
        val shape = content as? ArtContent.Shape ?: return emptyList()
        val halfWidth = shape.size.width / 2
        val halfHeight = shape.size.height / 2
        val transform = ArtTransform.of(this)
        val clip = clip as? ArtClip.Rect
        return (0 until STEPS).map { step ->
            val angle = step.toDouble() / STEPS * 2 * PI
            val point = shape.shape.edge(cos(angle), sin(angle), halfWidth, halfHeight)
            transform.apply(
                if (clip == null) {
                    point
                } else {
                    ArtVector(
                        point.x.coerceIn(clip.x - halfWidth, clip.x - halfWidth + clip.width),
                        point.y.coerceIn(clip.y - halfHeight, clip.y - halfHeight + clip.height),
                    )
                },
            )
        }
    }

private fun ArtShape.edge(
    cos: Double,
    sin: Double,
    halfWidth: Double,
    halfHeight: Double,
): ArtVector =
    when (this) {
        ArtShape.Ellipse, ArtShape.Circle -> {
            ArtVector(halfWidth * cos, halfHeight * sin)
        }

        // The upper half, with its flat side.
        is ArtShape.EllipseArc -> {
            ArtVector(halfWidth * cos, min(halfHeight * sin, 0.0))
        }

        ArtShape.Capsule -> {
            val radius = min(halfWidth, halfHeight)
            ArtVector(
                radius * cos + (if (cos < 0) -1 else 1) * (halfWidth - radius),
                radius * sin + (if (sin < 0) -1 else 1) * (halfHeight - radius),
            )
        }

        else -> {
            ArtVector(if (cos < 0) -halfWidth else halfWidth, if (sin < 0) -halfHeight else halfHeight)
        }
    }

/** The highest point a leaf draws, from its parent's centre. */
internal val ArtNode.top: Double? get() = outline.minOfOrNull { it.y }

/** The lowest. */
internal val ArtNode.bottom: Double? get() = outline.maxOfOrNull { it.y }

private const val STEPS = 72

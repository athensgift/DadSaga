package app.dadsaga.heroart.art

import androidx.compose.ui.geometry.Rect
import kotlin.math.max
import kotlin.math.min

/**
 * Where a node draws, in its own frame before its transform: the effects' offscreen layers are this big, and no bigger
 * than the drawing needs. Generous by a unit, since a stroke's miter can reach past half its width.
 */
internal object ArtBounds {
    fun of(node: ArtNode): Rect =
        when (val content = node.content) {
            is ArtContent.Shape -> {
                frameOf(content.size).inflate(strokeReach(content.paint))
            }

            is ArtContent.Symbol -> {
                val half = (content.pointSize * SYMBOL_REACH).toFloat()
                Rect(-half, -half, half, half)
            }

            is ArtContent.Text -> {
                val halfWidth = (content.pointSize * (TEXT_ADVANCE * content.text.length / 2 + TEXT_SLACK)).toFloat()
                val halfHeight = (content.pointSize * TEXT_HALF_LINE).toFloat()
                Rect(-halfWidth, -halfHeight, halfWidth, halfHeight)
            }

            is ArtContent.Group -> {
                content.children
                    .map { child ->
                        transformed(of(child).inflate(margin(child.effects)), ArtTransform.of(child))
                    }.reduceOrNull { a, b -> a.union(b) } ?: Rect.Zero
            }
        }

    /**
     * How far [effects] reach beyond what they act on: an outline its width, a glow four and a half radii, as the
     * renderer blurs it over one and a half.
     */
    fun margin(effects: List<ArtEffect>): Float =
        effects
            .sumOf {
                when (it) {
                    is ArtEffect.Outline -> it.width
                    is ArtEffect.Glow -> it.radius * GLOW_REACH
                }
            }.toFloat()

    private fun strokeReach(paint: ArtPaint): Float =
        when (paint) {
            is ArtPaint.Stroke -> (paint.stroke.width / 2).toFloat() + SLACK
            is ArtPaint.Fill, is ArtPaint.StrokeBorder -> SLACK
        }

    private fun transformed(
        rect: Rect,
        affine: Affine,
    ): Rect {
        val corners =
            listOf(
                ArtVector(rect.left.toDouble(), rect.top.toDouble()),
                ArtVector(rect.right.toDouble(), rect.top.toDouble()),
                ArtVector(rect.left.toDouble(), rect.bottom.toDouble()),
                ArtVector(rect.right.toDouble(), rect.bottom.toDouble()),
            ).map(affine::apply)
        return Rect(
            corners.minOf { it.x }.toFloat(),
            corners.minOf { it.y }.toFloat(),
            corners.maxOf { it.x }.toFloat(),
            corners.maxOf { it.y }.toFloat(),
        )
    }

    private fun Rect.union(other: Rect): Rect =
        Rect(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))

    private const val SLACK = 1f
    private const val GLOW_REACH = 4.5

    /** Half the symbol's box, as the renderer draws it, and a little more. */
    private const val SYMBOL_REACH = 0.9

    /** A heavy capital's advance against the point size, generously. */
    private const val TEXT_ADVANCE = 0.9

    /** Half a line's height against the point size, generously: the font's ascent and descent. */
    private const val TEXT_HALF_LINE = 0.75
    private const val TEXT_SLACK = 0.2
}

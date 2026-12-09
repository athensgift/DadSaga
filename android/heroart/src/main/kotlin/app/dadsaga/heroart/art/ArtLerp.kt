package app.dadsaga.heroart.art

/**
 * Two descriptions of one figure blended number by number (ADR-0095 §3): how the cheer springs, as SwiftUI animates
 * every modifier `ArtView` applies by the spring's progress. Pure. It blends a few numbers iOS doesn't animate (the
 * trapezoid's ratio, whose shape has no `animatableData`); the cheer changes none of them.
 *
 * Every number goes `a × (1 − f) + b × f`, so `f` 0 and 1 give the ends exactly and beyond them it extrapolates (the
 * spring's overshoot). Opacities stay in 0…1; sizes, widths and radii at 0 or above; an arc's fractions in 0…1. A
 * missing scale or rotation is the identity. Anything that isn't a number has to be equal: where it isn't, the node
 * switches from one end to the other at one half. The builders never get there: cheering changes numbers only.
 */
internal object ArtLerp {
    fun between(
        from: ArtNode,
        to: ArtNode,
        fraction: Double,
    ): ArtNode =
        when {
            from === to || from == to -> from
            fraction == 0.0 -> from
            fraction == 1.0 -> to
            !sameShape(from, to) -> if (fraction < HALF) from else to
            else -> node(from, to, fraction)
        }

    /** True when [a] and [b] are the same tree, with the same parts, kinds and colours, and only numbers differ. */
    fun differsOnlyInNumbers(
        a: ArtNode,
        b: ArtNode,
    ): Boolean =
        sameShape(a, b) &&
            a.children.size == b.children.size &&
            a.children.zip(b.children).all { (x, y) -> differsOnlyInNumbers(x, y) }

    private const val HALF = 0.5

    /** The node itself, not its children, agrees on everything but numbers. */
    private fun sameShape(
        a: ArtNode,
        b: ArtNode,
    ): Boolean =
        a.part == b.part &&
            sameContent(a.content, b.content) &&
            sameClip(a.clip, b.clip) &&
            a.effects.size == b.effects.size &&
            a.effects.zip(b.effects).all { (x, y) -> sameEffect(x, y) }

    private fun sameContent(
        a: ArtContent,
        b: ArtContent,
    ): Boolean =
        when (a) {
            is ArtContent.Shape -> {
                b is ArtContent.Shape && sameShapeKind(a.shape, b.shape) &&
                    samePaint(a.paint, b.paint)
            }

            is ArtContent.Symbol -> {
                b is ArtContent.Symbol && a.name == b.name && a.color.ref == b.color.ref
            }

            is ArtContent.Text -> {
                b is ArtContent.Text && a.text == b.text && a.color.ref == b.color.ref
            }

            is ArtContent.Group -> {
                b is ArtContent.Group && a.children.map { it.part } == b.children.map { it.part }
            }
        }

    private fun sameShapeKind(
        a: ArtShape,
        b: ArtShape,
    ): Boolean = a::class == b::class

    private fun samePaint(
        a: ArtPaint,
        b: ArtPaint,
    ): Boolean =
        when (a) {
            is ArtPaint.Fill -> {
                b is ArtPaint.Fill &&
                    when (val fill = a.fill) {
                        is ArtFill.Solid -> {
                            b.fill is ArtFill.Solid && fill.color.ref == b.fill.color.ref
                        }

                        is ArtFill.Gradient -> {
                            b.fill is ArtFill.Gradient &&
                                fill.top.ref == b.fill.top.ref &&
                                fill.bottom.ref == b.fill.bottom.ref
                        }
                    }
            }

            is ArtPaint.Stroke -> {
                b is ArtPaint.Stroke && a.color.ref == b.color.ref && sameStrokeKind(a.stroke, b.stroke)
            }

            is ArtPaint.StrokeBorder -> {
                b is ArtPaint.StrokeBorder && a.color.ref == b.color.ref && sameStrokeKind(a.stroke, b.stroke)
            }
        }

    private fun sameStrokeKind(
        a: ArtStroke,
        b: ArtStroke,
    ): Boolean = a.cap == b.cap && a.join == b.join && a.dash == b.dash

    private fun sameClip(
        a: ArtClip?,
        b: ArtClip?,
    ): Boolean =
        when (a) {
            null -> b == null
            is ArtClip.Rect -> b is ArtClip.Rect
            is ArtClip.Shape -> b is ArtClip.Shape && sameShapeKind(a.shape, b.shape)
        }

    private fun sameEffect(
        a: ArtEffect,
        b: ArtEffect,
    ): Boolean =
        when (a) {
            is ArtEffect.Outline -> b is ArtEffect.Outline && a.color.ref == b.color.ref
            is ArtEffect.Glow -> b is ArtEffect.Glow && a.color.ref == b.color.ref
        }

    // The blend, once the two agree on everything but numbers.

    private fun node(
        a: ArtNode,
        b: ArtNode,
        f: Double,
    ): ArtNode =
        ArtNode(
            part = a.part,
            content = content(a.content, b.content, f),
            scale = scale(a.scale, b.scale, f),
            rotation = rotation(a.rotation, b.rotation, f),
            offset = vector(a.offset, b.offset, f),
            opacity = unit(a.opacity, b.opacity, f),
            clip = clip(a.clip, b.clip, f),
            effects = a.effects.zip(b.effects) { x, y -> effect(x, y, f) },
        )

    private fun content(
        a: ArtContent,
        b: ArtContent,
        f: Double,
    ): ArtContent =
        when (a) {
            is ArtContent.Shape -> {
                b as ArtContent.Shape
                ArtContent.Shape(
                    shape = shape(a.shape, b.shape, f),
                    size = ArtSize(length(a.size.width, b.size.width, f), length(a.size.height, b.size.height, f)),
                    paint = paint(a.paint, b.paint, f),
                )
            }

            is ArtContent.Symbol -> {
                b as ArtContent.Symbol
                a.copy(pointSize = length(a.pointSize, b.pointSize, f), color = color(a.color, b.color, f))
            }

            is ArtContent.Text -> {
                b as ArtContent.Text
                a.copy(pointSize = length(a.pointSize, b.pointSize, f), color = color(a.color, b.color, f))
            }

            is ArtContent.Group -> {
                b as ArtContent.Group
                val children = a.children.zip(b.children) { x, y -> between(x, y, f) }
                if (children.indices.all { children[it] === a.children[it] }) a else ArtContent.Group(children)
            }
        }

    private fun shape(
        a: ArtShape,
        b: ArtShape,
        f: Double,
    ): ArtShape =
        when (a) {
            is ArtShape.RoundedRectangle -> {
                ArtShape.RoundedRectangle(length(a.cornerRadius, (b as ArtShape.RoundedRectangle).cornerRadius, f))
            }

            is ArtShape.UnevenRoundedRectangle -> {
                b as ArtShape.UnevenRoundedRectangle
                ArtShape.UnevenRoundedRectangle(
                    topLeading = length(a.topLeading, b.topLeading, f),
                    bottomLeading = length(a.bottomLeading, b.bottomLeading, f),
                    bottomTrailing = length(a.bottomTrailing, b.bottomTrailing, f),
                    topTrailing = length(a.topTrailing, b.topTrailing, f),
                )
            }

            is ArtShape.EllipseArc -> {
                b as ArtShape.EllipseArc
                ArtShape.EllipseArc(unit(a.start, b.start, f), unit(a.end, b.end, f))
            }

            is ArtShape.Trapezoid -> {
                ArtShape.Trapezoid(length(a.topRatio, (b as ArtShape.Trapezoid).topRatio, f))
            }

            // SwiftUI animates the mouth's `animatableData` past its ends too.
            is ArtShape.Mouth -> {
                ArtShape.Mouth(mix(a.openness, (b as ArtShape.Mouth).openness, f))
            }

            else -> {
                a
            }
        }

    private fun paint(
        a: ArtPaint,
        b: ArtPaint,
        f: Double,
    ): ArtPaint =
        when (a) {
            is ArtPaint.Fill -> {
                when (val fill = a.fill) {
                    is ArtFill.Solid -> {
                        ArtPaint.Fill(
                            ArtFill.Solid(color(fill.color, ((b as ArtPaint.Fill).fill as ArtFill.Solid).color, f)),
                        )
                    }

                    is ArtFill.Gradient -> {
                        val other = (b as ArtPaint.Fill).fill as ArtFill.Gradient
                        ArtPaint.Fill(
                            ArtFill.Gradient(color(fill.top, other.top, f), color(fill.bottom, other.bottom, f)),
                        )
                    }
                }
            }

            is ArtPaint.Stroke -> {
                b as ArtPaint.Stroke
                a.copy(color = color(a.color, b.color, f), stroke = stroke(a.stroke, b.stroke, f))
            }

            is ArtPaint.StrokeBorder -> {
                b as ArtPaint.StrokeBorder
                a.copy(color = color(a.color, b.color, f), stroke = stroke(a.stroke, b.stroke, f))
            }
        }

    private fun stroke(
        a: ArtStroke,
        b: ArtStroke,
        f: Double,
    ): ArtStroke = a.copy(width = length(a.width, b.width, f))

    private fun color(
        a: ArtColor,
        b: ArtColor,
        f: Double,
    ): ArtColor = a.copy(opacity = unit(a.opacity, b.opacity, f))

    private fun clip(
        a: ArtClip?,
        b: ArtClip?,
        f: Double,
    ): ArtClip? =
        when (a) {
            is ArtClip.Rect -> {
                b as ArtClip.Rect
                ArtClip.Rect(
                    mix(a.x, b.x, f),
                    mix(a.y, b.y, f),
                    length(a.width, b.width, f),
                    length(a.height, b.height, f),
                )
            }

            is ArtClip.Shape -> {
                ArtClip.Shape(shape(a.shape, (b as ArtClip.Shape).shape, f))
            }

            null -> {
                null
            }
        }

    private fun effect(
        a: ArtEffect,
        b: ArtEffect,
        f: Double,
    ): ArtEffect =
        when (a) {
            is ArtEffect.Outline -> {
                b as ArtEffect.Outline
                ArtEffect.Outline(length(a.width, b.width, f), color(a.color, b.color, f))
            }

            is ArtEffect.Glow -> {
                b as ArtEffect.Glow
                ArtEffect.Glow(color(a.color, b.color, f), length(a.radius, b.radius, f))
            }
        }

    private fun scale(
        a: ArtScale?,
        b: ArtScale?,
        f: Double,
    ): ArtScale? {
        if (a == null && b == null) return null
        val x = a ?: IDENTITY_SCALE
        val y = b ?: IDENTITY_SCALE
        return ArtScale(mix(x.x, y.x, f), mix(x.y, y.y, f), vector(x.pivot, y.pivot, f))
    }

    private fun rotation(
        a: ArtRotation?,
        b: ArtRotation?,
        f: Double,
    ): ArtRotation? {
        if (a == null && b == null) return null
        val x = a ?: IDENTITY_ROTATION
        val y = b ?: IDENTITY_ROTATION
        return ArtRotation(mix(x.degrees, y.degrees, f), vector(x.pivot, y.pivot, f))
    }

    private val IDENTITY_SCALE = ArtScale(1.0, 1.0)
    private val IDENTITY_ROTATION = ArtRotation(0.0)

    private fun vector(
        a: ArtVector,
        b: ArtVector,
        f: Double,
    ): ArtVector = if (a == b) a else ArtVector(mix(a.x, b.x, f), mix(a.y, b.y, f))

    /** Exact at both ends, and `a` itself when the two agree. */
    private fun mix(
        a: Double,
        b: Double,
        f: Double,
    ): Double = if (a == b) a else a * (1 - f) + b * f

    private fun length(
        a: Double,
        b: Double,
        f: Double,
    ): Double = mix(a, b, f).coerceAtLeast(0.0)

    private fun unit(
        a: Double,
        b: Double,
        f: Double,
    ): Double = mix(a, b, f).coerceIn(0.0, 1.0)
}

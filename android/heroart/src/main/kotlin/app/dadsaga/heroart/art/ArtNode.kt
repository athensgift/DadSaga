package app.dadsaga.heroart.art

// The dad as a description (ADR-0093), iOS's `ArtNode.swift`: a tree of shapes in the figure's design units, y down,
// that pure builders make and one renderer draws. `ContractHeroArtTests` replays iOS's tree to the bit. Every number is
// a `Double`, as Swift's; `Float` appears only when drawn.

/** A point or a distance in design units, y down. */
internal data class ArtVector(
    val x: Double,
    val y: Double,
) {
    companion object {
        val ZERO = ArtVector(0.0, 0.0)
    }
}

internal data class ArtSize(
    val width: Double,
    val height: Double,
)

/** Positive degrees turn clockwise on screen, about [pivot], measured from the node's centre. */
internal data class ArtRotation(
    val degrees: Double,
    val pivot: ArtVector = ArtVector.ZERO,
)

/** A scale about [pivot], measured from the node's centre. */
internal data class ArtScale(
    val x: Double,
    val y: Double,
    val pivot: ArtVector = ArtVector.ZERO,
)

/** What a leaf draws, filling its frame. The custom shapes' outlines are `HeroShapePaths`' and `Sparkle`'s. */
internal sealed interface ArtShape {
    data object Rectangle : ArtShape

    data class RoundedRectangle(
        val cornerRadius: Double,
    ) : ArtShape

    data class UnevenRoundedRectangle(
        val topLeading: Double,
        val bottomLeading: Double,
        val bottomTrailing: Double,
        val topTrailing: Double,
    ) : ArtShape

    data object Capsule : ArtShape

    data object Ellipse : ArtShape

    /** Inscribed in the shorter side, centred. */
    data object Circle : ArtShape

    /**
     * The arc of the ellipse between two fractions of a turn, from its rightmost point clockwise on screen: iOS's
     * `Ellipse().trim(from:to:)` (ADR-0094 §2). Filled, its chord closes it (the top half, 0.5 to 1, is a dome);
     * stroked, it is open. A gradient spans the whole ellipse's frame. Fractions other than quarter turns only on a
     * square frame, where an arc by angle and a trim along the outline agree.
     */
    data class EllipseArc(
        val start: Double,
        val end: Double,
    ) : ArtShape

    /** `topRatio` is the top edge's width against the bottom's: 0 is a triangle. */
    data class Trapezoid(
        val topRatio: Double,
    ) : ArtShape

    data object Shield : ArtShape

    data object CrestLetter : ArtShape

    /** A thin smile at 0, a wide open grin at 1. */
    data class Mouth(
        val openness: Double,
    ) : ArtShape

    data object Sparkle : ArtShape
}

/**
 * [dash] alternates the lengths drawn and skipped, in design units, from the outline's start; empty is a solid line.
 * The wardrobe's detailed icons dash their stitching.
 */
internal data class ArtStroke(
    val width: Double,
    val cap: Cap = Cap.BUTT,
    val join: Join = Join.MITER,
    val dash: List<Double> = emptyList(),
) {
    enum class Cap { BUTT, ROUND, SQUARE }

    enum class Join { MITER, ROUND, BEVEL }
}

/** One colour, or a vertical gradient over the leaf's frame, top then bottom. */
internal sealed interface ArtFill {
    data class Solid(
        val color: ArtColor,
    ) : ArtFill

    data class Gradient(
        val top: ArtColor,
        val bottom: ArtColor,
    ) : ArtFill
}

/** A stroke is centred on the outline; a strokeBorder lies inside it. */
internal sealed interface ArtPaint {
    data class Fill(
        val fill: ArtFill,
    ) : ArtPaint

    data class Stroke(
        val color: ArtColor,
        val stroke: ArtStroke,
    ) : ArtPaint

    data class StrokeBorder(
        val color: ArtColor,
        val stroke: ArtStroke,
    ) : ArtPaint
}

/** A leaf's clip: a rectangle in its frame (origin at the frame's top left), or a shape filling the frame. */
internal sealed interface ArtClip {
    data class Rect(
        val x: Double,
        val y: Double,
        val width: Double,
        val height: Double,
    ) : ArtClip

    data class Shape(
        val shape: ArtShape,
    ) : ArtClip
}

/** Applied to the node drawn as one layer, in order. */
internal sealed interface ArtEffect {
    /** Four hard shadows, +width and −width horizontally, then vertically: a cartoon outline. */
    data class Outline(
        val width: Double,
        val color: ArtColor,
    ) : ArtEffect

    /** One soft shadow. */
    data class Glow(
        val color: ArtColor,
        val radius: Double,
    ) : ArtEffect
}

/** A leaf's shape, a symbol, a line of text, or children. */
internal sealed interface ArtContent {
    data class Shape(
        val shape: ArtShape,
        val size: ArtSize,
        val paint: ArtPaint,
    ) : ArtContent

    /** Named as on iOS (`bolt.fill`), at a point size. */
    data class Symbol(
        val name: String,
        val pointSize: Double,
        val color: ArtColor,
    ) : ArtContent

    /**
     * A short string centred on the node, in the system's sans at its heaviest weight (iOS draws it black, rounded):
     * the wardrobe's block letters (ADR-0108 §6).
     */
    data class Text(
        val text: String,
        val pointSize: Double,
        val color: ArtColor,
    ) : ArtContent

    /** Drawn back to front. */
    data class Group(
        val children: List<ArtNode>,
    ) : ArtContent
}

/**
 * A node of the drawing. Its centre sits at its parent's centre plus [offset]; it is scaled, then rotated, then offset
 * ([ArtTransform]). Opacity and clip are on leaves only. [part] is unique among siblings.
 */
internal data class ArtNode(
    val part: String,
    val content: ArtContent,
    val scale: ArtScale? = null,
    val rotation: ArtRotation? = null,
    val offset: ArtVector = ArtVector.ZERO,
    /** Leaves only. */
    val opacity: Double = 1.0,
    /** Leaves only. */
    val clip: ArtClip? = null,
    val effects: List<ArtEffect> = emptyList(),
) {
    val children: List<ArtNode> get() = (content as? ArtContent.Group)?.children.orEmpty()

    /** The same node, moved by ([x], [y]) and renamed. */
    fun placed(
        part: String,
        x: Double = 0.0,
        y: Double = 0.0,
    ): ArtNode = copy(part = part, offset = ArtVector(x, y))
}

/** A leaf shape of [width] × [height], centred at ([x], [y]) from its parent's centre. */
internal fun shape(
    part: String,
    shape: ArtShape,
    width: Double,
    height: Double,
    paint: ArtPaint,
    x: Double = 0.0,
    y: Double = 0.0,
    rotation: ArtRotation? = null,
    scale: ArtScale? = null,
    opacity: Double = 1.0,
    clip: ArtClip? = null,
): ArtNode =
    ArtNode(
        part = part,
        content = ArtContent.Shape(shape, ArtSize(width, height), paint),
        scale = scale,
        rotation = rotation,
        offset = ArtVector(x, y),
        opacity = opacity,
        clip = clip,
    )

/** A line of [text] at [pointSize] design units, centred at ([x], [y]) from its parent's centre. */
internal fun text(
    part: String,
    text: String,
    pointSize: Double,
    color: ArtColor,
    x: Double = 0.0,
    y: Double = 0.0,
): ArtNode = ArtNode(part = part, content = ArtContent.Text(text, pointSize, color), offset = ArtVector(x, y))

/** Children drawn back to front, centred at ([x], [y]) from the parent's centre. */
internal fun group(
    part: String,
    children: List<ArtNode>,
    x: Double = 0.0,
    y: Double = 0.0,
    rotation: ArtRotation? = null,
    scale: ArtScale? = null,
): ArtNode =
    ArtNode(
        part = part,
        content = ArtContent.Group(children),
        scale = scale,
        rotation = rotation,
        offset = ArtVector(x, y),
    )

/** [degrees] about the point ([x], [y]) from the node's centre. */
internal fun degrees(
    degrees: Double,
    x: Double = 0.0,
    y: Double = 0.0,
): ArtRotation = ArtRotation(degrees, ArtVector(x, y))

internal fun solid(color: ArtColor): ArtPaint = ArtPaint.Fill(ArtFill.Solid(color))

internal fun gradient(
    top: ArtColor,
    bottom: ArtColor,
): ArtPaint = ArtPaint.Fill(ArtFill.Gradient(top, bottom))

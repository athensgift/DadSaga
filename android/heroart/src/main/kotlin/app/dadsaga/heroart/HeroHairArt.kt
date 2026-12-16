@file:Suppress("MagicNumber", "TooManyFunctions") // iOS's design units, verbatim, and its builders, one per style.

package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtClip
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtSize
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.gradient
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.hair
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.skin
import app.dadsaga.heroart.art.solid

// The dad's hair (ADR-0044, ADR-0131 §7), iOS's `HeroHair.swift`: each style free, and under a hat. Short, curly, long
// and shaved are drawn alike in both, since every hat covers what rises above it.

private class Braid(
    val name: String,
    /** -1 for the braid on the left of the drawing, 1 on the right. */
    val side: Double,
    val x: Double,
    val tilt: Double,
    val isOuter: Boolean,
)

/**
 * Everything of the hair behind the head, back to front: the edge of the hair on top, so that its line never crosses
 * the face, then the hair itself, then what closes the gap at the temples.
 */
internal fun HeroFigureArt.hairBehind(
    features: HeroFeatures,
    skin: AvatarSkin,
    hatEdge: Double?,
): List<ArtNode> {
    val tones = features.hairColor.tones
    val hair = listOf(tones.hair, tones.temple).map { solid(hair(it)) }
    val onTop = hairOnTop(features, skin, hatEdge)?.children.orEmpty()
    val edges = silhouettes(onTop.filter { (it.content as? ArtContent.Shape)?.paint in hair }, tones.edge)
    return (if (edges.isEmpty()) emptyList() else listOf(group("hair.edge", edges))) +
        hairMass(features, hatEdge) + underHair(features, hatEdge)
}

private fun hairMass(
    features: HeroFeatures,
    hatEdge: Double?,
): List<ArtNode> {
    val tones = features.hairColor.tones
    val edge = roomUnder(hatEdge, tones)
    return when (features.hair) {
        HeroFeatures.Hair.LONG -> {
            longHair(tones)
        }

        HeroFeatures.Hair.AFRO -> {
            afro(tones, edge)
        }

        HeroFeatures.Hair.BRAIDS -> {
            braids(tones, edge)
        }

        HeroFeatures.Hair.BUN -> {
            bun(tones, edge)
        }

        HeroFeatures.Hair.PONYTAIL -> {
            ponytail(tones, edge)
        }

        HeroFeatures.Hair.SHORT, HeroFeatures.Hair.SIDE_PART, HeroFeatures.Hair.CURLY, HeroFeatures.Hair.SHAVED,
        HeroFeatures.Hair.THINNING, HeroFeatures.Hair.TURBAN,
        -> {
            emptyList()
        }
    }
}

/** Hair over the face's top edge; `null` when none shows. */
internal fun HeroFigureArt.hairOnTop(
    features: HeroFeatures,
    skin: AvatarSkin,
    hatEdge: Double?,
): ArtNode? {
    val tones = features.hairColor.tones
    val edge = roomUnder(hatEdge, tones)
    val parts =
        when (features.hair) {
            HeroFeatures.Hair.SHORT, HeroFeatures.Hair.LONG -> domeAndSideburns(tones)
            HeroFeatures.Hair.CURLY -> curls(tones)
            HeroFeatures.Hair.SHAVED -> shavedHead(tones)
            HeroFeatures.Hair.THINNING -> thinning(tones, edge)
            HeroFeatures.Hair.AFRO -> if (edge == null) listOf(dome(tones, height = 24.0)) else null
            HeroFeatures.Hair.BRAIDS -> if (edge == null) braidedTop(tones, skin) else null
            HeroFeatures.Hair.BUN, HeroFeatures.Hair.PONYTAIL -> pulledBack(tones, edge)
            HeroFeatures.Hair.SIDE_PART -> sidePart(tones, skin, edge)
            HeroFeatures.Hair.TURBAN -> null
        }
    return parts?.let { group("hair", it) }
}

// Styles

private fun domeAndSideburns(tones: HairTones): List<ArtNode> =
    listOf(dome(tones, height = 26.0)) + sideburns(tones) + crownStrands(tones)

private fun sideburns(tones: HairTones): List<ArtNode> =
    listOf(
        shape("sideburn.left", ArtShape.Capsule, 5.0, 11.0, solid(hair(tones.temple)), x = -19.0, y = -34.0),
        shape("sideburn.right", ArtShape.Capsule, 5.0, 11.0, solid(hair(tones.temple)), x = 19.0, y = -34.0),
    )

/** Down to the jaw on both sides of the face, so it shows under every hat. */
private fun longHair(tones: HairTones): List<ArtNode> =
    edged(
        listOf(
            shape(
                "hair.back",
                ArtShape.RoundedRectangle(12.0),
                48.0,
                36.0,
                gradient(hair(tones.hair), hair(tones.hair, 0.9)),
                y = -28.0,
            ),
        ),
        tones.edge,
    ) +
        strands(
            tones.hairStrand,
            "hair.back",
            listOf(HairStrand(-22.0, -22.0, 4.0), HairStrand(22.0, -22.0, -4.0)),
            length = 13.0,
        )

private fun curls(tones: HairTones): List<ArtNode> {
    // Where the curls sit along the top of the head.
    val curls = listOf(-15.0 to -37.0, -7.5 to -41.5, 0.0 to -43.0, 7.5 to -41.5, 15.0 to -37.0)
    return curls.mapIndexed { index, (x, y) ->
        shape("curl.$index", ArtShape.Circle, 14.0, 14.0, solid(hair(tones.hair)), x = x, y = y)
    } +
        listOf(
            shape("curl.left", ArtShape.Circle, 7.0, 7.0, solid(hair(tones.temple)), x = -19.5, y = -32.0),
            shape("curl.right", ArtShape.Circle, 7.0, 7.0, solid(hair(tones.temple)), x = 19.5, y = -32.0),
        ) + crownStrands(tones)
}

/**
 * No hair to speak of: a faint shadow of it and a highlight on the scalp. The shadow is the top of the head itself, so
 * it never stands out above the scalp.
 */
private fun shavedHead(tones: HairTones): List<ArtNode> =
    listOf(scalpShadow(tones, height = 10.0, opacity = 0.22), scalpShine())

/** Short hair at the sides, following the head down to the ears, and a bare top with the faintest shadow. */
private fun thinning(
    tones: HairTones,
    hatEdge: Double?,
): List<ArtNode> {
    // The rim of a circle just larger than the face, which is 40 wide and centred at y -24.
    val size = 42.0
    val top = hatEdge ?: -39.5

    fun side(
        part: String,
        x: Double,
    ): ArtNode =
        shape(
            part,
            ArtShape.Circle,
            size,
            size,
            solid(hair(tones.temple)),
            y = -24.0,
            clip = ArtClip.Rect(x, top + 24 + size / 2, 5.0, -28 - top),
        )
    val sides = listOf(side("side.left", x = 0.0), side("side.right", x = size - 5))
    if (hatEdge != null) return sides
    return listOf(scalpShadow(tones, height = 8.5, opacity = 0.15), scalpShine()) + sides
}

/** A round mass around the head, or what a hat leaves of it at both sides. */
private fun afro(
    tones: HairTones,
    hatEdge: Double?,
): List<ArtNode> {
    fun puffs(
        points: List<Pair<Double, Double>>,
        size: Double,
    ): List<ArtNode> =
        points.mapIndexed { index, (x, y) ->
            shape("afro.$index", ArtShape.Circle, size, size, solid(hair(tones.hair)), x = x, y = y)
        }
    if (hatEdge != null) {
        val sides = listOf(-21.0, 21.0).flatMap { listOf(it to hatEdge + 7.5, it * 1.05 to hatEdge + 15) }
        return edged(puffs(sides, size = 15.0), tones.edge) +
            strands(
                tones.hairStrand,
                "afro",
                listOf(HairStrand(-24.0, hatEdge + 11, 10.0), HairStrand(24.0, hatEdge + 11, -10.0)),
                length = 7.0,
            )
    }
    val around =
        listOf(
            -17.5 to -27.0,
            -18.5 to -36.0,
            -14.5 to -44.0,
            -8.0 to -49.0,
            0.0 to -50.5,
            8.0 to -49.0,
            14.5 to -44.0,
            18.5 to -36.0,
            17.5 to -27.0,
        )
    return edged(
        listOf(shape("afro", ArtShape.Circle, 42.0, 42.0, solid(hair(tones.hair)), y = -34.0)) +
            puffs(around, size = 11.5),
        tones.edge,
    ) +
        strands(
            tones.hairStrand,
            "afro",
            listOf(
                HairStrand(-20.0, -36.0, 10.0),
                HairStrand(-13.0, -47.0, 40.0),
                HairStrand(0.0, -51.5, 90.0),
                HairStrand(13.0, -47.0, -40.0),
                HairStrand(20.0, -36.0, -10.0),
            ),
            length = 6.0,
        )
}

/** The top the braids fall from, with the rows between them in the scalp's colour. */
private fun braidedTop(
    tones: HairTones,
    skin: AvatarSkin,
): List<ArtNode> {
    val rows =
        listOf(
            HairStrand(-12.0, -43.0, 30.0),
            HairStrand(-4.0, -45.0, 10.0),
            HairStrand(4.0, -45.0, -10.0),
            HairStrand(12.0, -43.0, -30.0),
        )
    return listOf(dome(tones, height = 24.0)) +
        rows.mapIndexed { index, row ->
            shape(
                "row.$index",
                ArtShape.Capsule,
                1.2,
                9.0,
                solid(skin(skin, AvatarSkin.Part.SHADE)),
                x = row.x,
                y = row.y,
                rotation = degrees(row.tilt),
            )
        }
}

/** Two braids a side, down to the jaw, fanning out from under the hair on top or the hat's edge. */
private fun braids(
    tones: HairTones,
    hatEdge: Double?,
): List<ArtNode> {
    val top = hatEdge?.let { it + 0.5 } ?: -41.0
    val bottom = -8.0
    val columns =
        listOf(
            Braid("left.back", side = -1.0, x = 19.5, tilt = 14.0, isOuter = true),
            Braid("right.back", side = 1.0, x = 19.5, tilt = 14.0, isOuter = true),
            Braid("left.front", side = -1.0, x = 17.5, tilt = 4.0, isOuter = false),
            Braid("right.front", side = 1.0, x = 17.5, tilt = 4.0, isOuter = false),
        )
    // Light on dark hair, dark on white: where the strands cross.
    val crossing = tones.edge?.let { hair(it) } ?: ink(HeroInk.HIGHLIGHT, 0.22)
    return columns.flatMap { column ->
        val length = bottom - top - (if (column.isOuter) 4.0 else 0.0)
        val tilt = -column.side * column.tilt
        val braid =
            shape(
                "braid.${column.name}",
                ArtShape.Capsule,
                5.8,
                length,
                solid(hair(if (column.isOuter) tones.temple else tones.hair)),
                x = column.side * column.x,
                y = top + length / 2,
                rotation = degrees(tilt, y = -length / 2),
            )
        edged(listOf(braid), tones.edge) +
            (1..((length - 6.5) / 4.5).toInt()).map { index ->
                val down = index * 4.5 + 2.5
                shape(
                    "crossing.${column.name}.$index",
                    ArtShape.Capsule,
                    5.0,
                    1.0,
                    solid(crossing),
                    x = column.side * column.x,
                    y = top + down,
                    // About the braid's top, like the braid.
                    rotation = degrees(tilt, y = -down),
                )
            }
    }
}

/** On top, or tied at the nape when a hat is in the way. */
private fun bun(
    tones: HairTones,
    hatEdge: Double?,
): List<ArtNode> {
    val place = if (hatEdge == null) ArtVector(0.0, -50.0) else ArtVector(22.5, -12.5)
    return edged(
        listOfNotNull(
            hatEdge?.let { sweptBack(tones, it) },
            shape("bun", ArtShape.Circle, 12.0, 12.0, solid(hair(tones.hair)), x = place.x, y = place.y),
        ),
        tones.edge,
    ) + strands(tones.hairStrand, "bun", listOf(HairStrand(place.x + 2, place.y - 2, 50.0)), length = 6.0)
}

/**
 * Tied at the back and falling to one side, since the dad is only seen from the front: from the crown down to the
 * shoulder, or from the nape when a hat is in the way.
 */
private fun ponytail(
    tones: HairTones,
    hatEdge: Double?,
): List<ArtNode> {
    val hair = solid(hair(tones.hair))
    if (hatEdge != null) {
        val tail = shape("tail", ArtShape.Ellipse, 10.0, 21.0, hair, x = 23.5, y = -13.0, rotation = degrees(-20.0))
        return edged(listOf(sweptBack(tones, hatEdge), tail), tones.edge) +
            strands(tones.hairStrand, "tail", listOf(HairStrand(25.0, -12.0, -20.0)), length = 11.0)
    }
    return edged(
        listOf(
            shape("tail.top", ArtShape.Ellipse, 19.0, 13.0, hair, x = 16.5, y = -44.0, rotation = degrees(38.0)),
            shape("tail", ArtShape.Ellipse, 11.0, 33.0, hair, x = 24.5, y = -25.5, rotation = degrees(-7.0)),
        ),
        tones.edge,
    ) +
        strands(
            tones.hairStrand,
            "tail",
            listOf(HairStrand(25.0, -30.0, -7.0), HairStrand(27.0, -19.0, -7.0)),
            length = 11.0,
        )
}

/** From under the hat, around the ear, to where the hair is tied: what joins the bun or the tail to the head. */
private fun sweptBack(
    tones: HairTones,
    hatEdge: Double,
): ArtNode {
    val height = -11 - hatEdge
    return shape("swept", ArtShape.Ellipse, 16.0, height, solid(hair(tones.hair)), x = 18.5, y = hatEdge + height / 2)
}

/** Flat on the head, for the bun or the ponytail behind it. */
private fun pulledBack(
    tones: HairTones,
    hatEdge: Double?,
): List<ArtNode> {
    val y = hatEdge?.let { it + 4 } ?: -35.0
    val sides =
        listOf(
            shape("sideburn.left", ArtShape.Capsule, 4.0, 8.0, solid(hair(tones.temple)), x = -19.0, y = y),
            shape("sideburn.right", ArtShape.Capsule, 4.0, 8.0, solid(hair(tones.temple)), x = 19.0, y = y),
        )
    if (hatEdge != null) return sides
    return listOf(dome(tones, height = 20.0)) + sides + crownStrands(tones)
}

private fun sidePart(
    tones: HairTones,
    skin: AvatarSkin,
    hatEdge: Double?,
): List<ArtNode> {
    if (hatEdge != null) return domeAndSideburns(tones)
    val sweep =
        shape(
            "sweep",
            ArtShape.Ellipse,
            29.0,
            12.0,
            solid(hair(tones.hair)),
            x = 5.0,
            y = -45.0,
            rotation = degrees(13.0),
        )
    val part =
        shape(
            "part",
            ArtShape.Capsule,
            1.6,
            10.0,
            solid(skin(skin, AvatarSkin.Part.SHADE)),
            x = -9.5,
            y = -44.5,
            rotation = degrees(16.0),
        )
    return listOf(dome(tones, height = 26.0)) + sideburns(tones) + sweep + crownStrands(tones) + part
}

// Pieces

/** How far the silhouette of [edged] reaches past the hair. */
private const val EDGE_WIDTH = 0.8

/** Where hair may start under a hat: its edge, or lower by the width of the hair's own. */
private fun roomUnder(
    hatEdge: Double?,
    tones: HairTones,
): Double? = hatEdge?.let { if (tones.edge == null) it else it + EDGE_WIDTH }

/** Between the hair and the curve of the head, at the temples, where the background would show through. */
private fun underHair(
    features: HeroFeatures,
    hatEdge: Double?,
): List<ArtNode> {
    val tones = features.hairColor.tones
    val top =
        when (features.hair) {
            HeroFeatures.Hair.SHORT, HeroFeatures.Hair.SIDE_PART -> {
                -40.0
            }

            HeroFeatures.Hair.BRAIDS, HeroFeatures.Hair.BUN, HeroFeatures.Hair.PONYTAIL -> {
                roomUnder(hatEdge, tones) ?: -40.0
            }

            HeroFeatures.Hair.AFRO, HeroFeatures.Hair.CURLY, HeroFeatures.Hair.LONG, HeroFeatures.Hair.SHAVED,
            HeroFeatures.Hair.THINNING, HeroFeatures.Hair.TURBAN,
            -> {
                return emptyList()
            }
        }
    val height = -31.5 - top
    return listOf(
        shape("hair.under", ArtShape.Rectangle, 39.0, height, solid(hair(tones.temple)), y = top + height / 2),
    )
}

private fun dome(
    tones: HairTones,
    height: Double,
): ArtNode = shape("dome", ArtShape.EllipseArc(0.5, 1.0), 42.0, height, solid(hair(tones.hair)), y = -39.0)

private fun scalpShadow(
    tones: HairTones,
    height: Double,
    opacity: Double,
): ArtNode =
    shape(
        "shadow",
        ArtShape.Circle,
        40.0,
        40.0,
        solid(hair(tones.shadow, opacity)),
        y = -24.0,
        clip = ArtClip.Rect(0.0, 0.0, 40.0, height),
    )

private fun scalpShine(): ArtNode =
    shape(
        "shine",
        ArtShape.Capsule,
        10.0,
        3.0,
        solid(ink(HeroInk.HIGHLIGHT, 0.45)),
        x = -7.0,
        y = -41.0,
        rotation = degrees(-18.0),
    )

private fun crownStrands(tones: HairTones): List<ArtNode> =
    strands(
        tones.hairStrand,
        "hair",
        listOf(
            HairStrand(-12.0, -42.0, 35.0),
            HairStrand(-4.0, -44.5, 12.0),
            HairStrand(5.0, -44.5, -14.0),
            HairStrand(13.0, -42.0, -36.0),
        ),
        length = 7.0,
    )

/** Thin lines of a second tone; none when the colour has one tone. */
internal fun strands(
    tone: HairTone?,
    part: String,
    places: List<HairStrand>,
    length: Double,
    width: Double = 1.5,
): List<ArtNode> {
    if (tone == null) return emptyList()
    return places.mapIndexed { index, place ->
        shape(
            "$part.strand.$index",
            ArtShape.Capsule,
            width,
            length,
            solid(hair(tone)),
            x = place.x,
            y = place.y,
            rotation = degrees(place.tilt),
        )
    }
}

/**
 * The shapes over one silhouette of [edge], [EDGE_WIDTH] larger all around; the shapes alone when the colour needs
 * none.
 */
internal fun edged(
    shapes: List<ArtNode>,
    edge: HairTone?,
): List<ArtNode> = silhouettes(shapes, edge) + shapes

/** The silhouette alone, for when something is drawn between it and the shapes. */
internal fun silhouettes(
    shapes: List<ArtNode>,
    edge: HairTone?,
): List<ArtNode> {
    if (edge == null) return emptyList()
    return shapes.mapNotNull { node ->
        val content = node.content as? ArtContent.Shape ?: return@mapNotNull null
        // Half of an ellipse: its flat side is at the frame's centre, so it moves down by the edge's width.
        val isArc = content.shape is ArtShape.EllipseArc
        val width = content.size.width + 2 * EDGE_WIDTH
        val height = content.size.height + 2 * EDGE_WIDTH
        val clip = node.clip
        node.copy(
            part = "${node.part}.edge",
            content =
                ArtContent.Shape(
                    content.shape,
                    ArtSize(width, if (isArc) height + 2 * EDGE_WIDTH else height),
                    solid(hair(edge)),
                ),
            offset = if (isArc) node.offset.copy(y = node.offset.y + EDGE_WIDTH) else node.offset,
            clip =
                if (clip is ArtClip.Rect) {
                    clip.copy(width = clip.width + 2 * EDGE_WIDTH, height = clip.height + 2 * EDGE_WIDTH)
                } else {
                    clip
                },
        )
    }
}

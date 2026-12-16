@file:Suppress("MagicNumber") // iOS's design units, verbatim; the golden checks each.

package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtClip
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.gradient
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.hair
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.solid

// The dad's beard and the mouth it surrounds (ADR-0044, ADR-0131 §7), iOS's `HeroBeard.swift`.

internal fun HeroFigureArt.beard(
    features: HeroFeatures,
    isCheering: Boolean,
): ArtNode {
    val tones = features.hairColor.tones
    val isOnBeard =
        when (features.beard) {
            HeroFeatures.Beard.FULL, HeroFeatures.Beard.SHORT, HeroFeatures.Beard.LONG -> true

            HeroFeatures.Beard.NONE, HeroFeatures.Beard.MOUSTACHE, HeroFeatures.Beard.GOATEE,
            HeroFeatures.Beard.STUBBLE,
            -> false
        }
    // A white smile needs an outline to read on skin, and in a white beard.
    val mouth = mouth(isCheering, isOnBeard, isOutlined = !isOnBeard || tones.edge != null)
    return group("beard", beardParts(features.beard, tones) + mouth)
}

private fun beardParts(
    beard: HeroFeatures.Beard,
    tones: HairTones,
): List<ArtNode> {
    val hair = solid(hair(tones.beard))
    return when (beard) {
        HeroFeatures.Beard.FULL -> {
            edged(listOf(jaw(tones.beard, height = 18.0)), tones.edge) +
                edged(listOf(shape("moustache", ArtShape.Capsule, 19.0, 6.0, hair, y = -20.0)), tones.edge) +
                strands(tones.beardStrand, "beard", JAW_STRANDS, length = 5.0, width = 1.1)
        }

        HeroFeatures.Beard.SHORT -> {
            // Up to the top of the smile (y -17), so the whole smile sits on the beard.
            edged(listOf(jaw(tones.beard, height = 14.0)), tones.edge) +
                edged(listOf(shape("moustache", ArtShape.Capsule, 15.0, 4.0, hair, y = -19.5)), tones.edge) +
                strands(tones.beardStrand, "beard", JAW_STRANDS, length = 4.0, width = 1.1)
        }

        HeroFeatures.Beard.LONG -> {
            edged(
                listOf(
                    shape("tip", ArtShape.Ellipse, 20.0, 13.0, hair, y = -6.0),
                    shape("length", ArtShape.Ellipse, 29.0, 15.0, hair, y = -8.5),
                    jaw(tones.beard, height = 18.0),
                ),
                tones.edge,
            ) + edged(listOf(shape("moustache", ArtShape.Capsule, 19.0, 6.0, hair, y = -20.0)), tones.edge) +
                strands(
                    tones.beardStrand,
                    "beard",
                    JAW_STRANDS + listOf(HairStrand(-3.0, -3.0, 6.0), HairStrand(3.0, -3.0, -6.0)),
                    length = 5.0,
                    width = 1.1,
                )
        }

        HeroFeatures.Beard.MOUSTACHE -> {
            edged(moustache(hair), tones.edge)
        }

        HeroFeatures.Beard.GOATEE -> {
            edged(moustache(hair) + shape("chin", ArtShape.Ellipse, 13.0, 7.6, hair, y = -8.6), tones.edge) +
                strands(tones.beardStrand, "beard", listOf(HairStrand(0.0, -8.4, 0.0)), length = 4.0, width = 1.1)
        }

        HeroFeatures.Beard.STUBBLE -> {
            stubble(tones.shadow)
        }

        HeroFeatures.Beard.NONE -> {
            emptyList()
        }
    }
}

private val JAW_STRANDS =
    listOf(
        HairStrand(-14.0, -16.0, -14.0),
        HairStrand(-9.0, -9.5, -24.0),
        HairStrand(9.0, -9.5, 24.0),
        HairStrand(14.0, -16.0, 14.0),
    )

/** Along the jaw and the chin, clear of the smile. */
private val STUBBLE_DOTS =
    listOf(
        14.5 to -16.0,
        11.0 to -14.0,
        13.0 to -12.0,
        9.0 to -10.5,
        10.5 to -8.0,
        6.0 to -8.0,
        6.8 to -6.4,
        2.5 to -7.5,
        3.0 to -5.0,
    ).flatMap { (x, y) -> listOf(ArtVector(-x, y), ArtVector(x, y)) }

/** Dots over the faintest shadow: skin shows between them, so it isn't a short beard. */
private fun stubble(tone: HairTone): List<ArtNode> =
    listOf(
        shape(
            "stubble",
            ArtShape.Circle,
            40.0,
            40.0,
            solid(hair(tone, 0.1)),
            y = -24.0,
            clip = ArtClip.Rect(0.0, 26.0, 40.0, 14.0),
        ),
    ) +
        STUBBLE_DOTS.mapIndexed { index, dot ->
            shape("stubble.dot.$index", ArtShape.Circle, 1.3, 1.3, solid(hair(tone, 0.75)), x = dot.x, y = dot.y)
        }

/** The bottom of the face, [height] high, in the beard's tone. */
private fun jaw(
    tone: HairTone,
    height: Double,
): ArtNode =
    shape(
        "jaw",
        ArtShape.Circle,
        40.0,
        40.0,
        gradient(hair(tone), hair(tone, 0.85)),
        y = -24.0,
        clip = ArtClip.Rect(0.0, 40 - height, 40.0, height),
    )

/** Alone on the lip, in two halves, between the nose and the smile. */
private fun moustache(hair: ArtPaint): List<ArtNode> =
    listOf(
        shape("moustache.left", ArtShape.Ellipse, 11.0, 4.5, hair, x = -4.5, y = -19.0, rotation = degrees(-12.0)),
        shape("moustache.right", ArtShape.Ellipse, 11.0, 4.5, hair, x = 4.5, y = -19.0, rotation = degrees(12.0)),
    )

/** The inner mouth is always there, transparent at rest, so the cheer's spring fades it in. */
private fun mouth(
    isCheering: Boolean,
    isOnBeard: Boolean,
    isOutlined: Boolean,
): ArtNode {
    val mouth = ArtShape.Mouth(if (isCheering) 1.0 else 0.0)
    val parts =
        mutableListOf(
            shape("lips", mouth, 12.0, 9.0, solid(ink(HeroInk.HIGHLIGHT))),
            // Scaled about the top of the 12 × 9 mouth.
            shape(
                "inner",
                mouth,
                12.0,
                9.0,
                solid(ink(HeroInk.INK)),
                y = 1.2,
                scale = ArtScale(0.62, 0.62, ArtVector(0.0, -4.5)),
                opacity = if (isCheering) 1.0 else 0.0,
            ),
        )
    if (isOutlined) parts += shape("outline", mouth, 12.0, 9.0, ArtPaint.Stroke(ink(HeroInk.INK), ArtStroke(1.0)))
    return group("mouth", parts, y = if (isOnBeard) -12.5 else -14.0)
}

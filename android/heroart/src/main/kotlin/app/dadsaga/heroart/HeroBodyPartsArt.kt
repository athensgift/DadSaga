@file:Suppress("MagicNumber") // iOS's design units, verbatim; the golden checks each.

package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.hair
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.skin
import app.dadsaga.heroart.art.solid

// The parts every dad shares: legs, arms and head, iOS's `HeroBodyParts.swift`. Coordinates are in the figure's
// design canvas.

private val SIDES = listOf("left" to -1.0, "right" to 1.0)

/** Left leg first. */
internal fun HeroFigureArt.legs(style: HeroStyle): ArtNode =
    group(
        "legs",
        listOf("left" to -9.0, "right" to 9.0).flatMap { (name, side) ->
            listOf(
                shape(
                    "trouser.$name",
                    ArtShape.RoundedRectangle(5.0),
                    13.0,
                    22.0,
                    solid(style.trousers),
                    x = side,
                    y = 40.0,
                ),
                shape("shoe.$name", ArtShape.RoundedRectangle(4.0), 17.0, 11.0, solid(style.shoes), side * 1.15, 51.5),
                shape("cuff.$name", ArtShape.Capsule, 15.0, 4.0, solid(style.cuff), x = side * 1.05, y = 46.5),
                shape("sole.$name", ArtShape.Capsule, 18.0, 3.0, solid(ink(HeroInk.INK)), x = side * 1.15, y = 56.5),
            )
        },
    )

/**
 * An arm turned by [angle] about its shoulder. What the hand holds is counter-rotated, so it stays upright while the
 * arm moves.
 */
@Suppress("LongParameterList") // iOS's.
internal fun HeroFigureArt.arm(
    style: HeroStyle,
    isRight: Boolean,
    angle: Double,
    sway: Double,
    equipment: HeroEquipment,
    skin: AvatarSkin,
): ArtNode {
    val held =
        if (isRight) {
            heldItem(style, sway)
        } else {
            equipment.item(HeroItem.Slot.LEFT_HAND)?.let { leftHandItem(it, glow = 0.5 + sway / 8) }
        }
    val hand =
        group(
            "hand",
            listOfNotNull(
                shape("palm", ArtShape.Circle, 10.0, 10.0, solid(skin(skin, AvatarSkin.Part.BASE))),
                held?.let { group("held", listOf(it), rotation = degrees(-angle)) },
            ),
            // Was a `VStack(spacing: -3)` of the sleeve (22 high), the cuff (6) and the hand (10): 32 high, so the
            // sleeve's centre is 5 above the stack's, the cuff's 6 below and the hand's 11 below.
            y = 11.0,
        )
    return group(
        if (isRight) "arm.right" else "arm.left",
        listOf(
            shape("sleeve", ArtShape.Capsule, style.armWidth, 22.0, style.sleeve(skin), y = -5.0),
            shape("cuff", ArtShape.Capsule, style.armWidth + 1, 6.0, solid(style.cuff), y = 6.0),
            hand,
        ),
        x = if (isRight) style.shoulderOffset else -style.shoulderOffset,
        y = 14.0,
        // Anchored at the top of the 32-high stack.
        rotation = degrees(angle, y = -16.0),
    )
}

/**
 * The head, with the dad's own features. [glasses] is what he wears once his hero and his choice have met
 * (`HeroStyle.wornGlasses`); [hatEdge] is the lower edge of his hero's hat, `null` without one. Hair is in
 * `HeroHairArt.kt`, beards in `HeroBeardArt.kt`.
 */
@Suppress("LongParameterList") // iOS's.
internal fun HeroFigureArt.head(
    pose: HeroPose,
    isCheering: Boolean,
    glasses: WornGlasses,
    features: HeroFeatures,
    skin: AvatarSkin,
    hatEdge: Double?,
): ArtNode {
    val tones = features.hairColor.tones
    val parts = hairBehind(features, skin, hatEdge).toMutableList()
    parts +=
        SIDES.map { (name, side) ->
            shape(
                "ear.$name",
                ArtShape.Circle,
                8.0,
                8.0,
                solid(skin(skin, AvatarSkin.Part.SHADE)),
                x = side * 20,
                y = -23.0,
            )
        }
    parts += shape("face", ArtShape.Circle, 40.0, 40.0, solid(skin(skin, AvatarSkin.Part.BASE)), y = -24.0)
    hairOnTop(features, skin, hatEdge)?.let { parts += it }
    parts +=
        SIDES.map { (name, side) ->
            shape("blush.$name", ArtShape.Circle, 7.0, 7.0, solid(ink(HeroInk.BLUSH, 0.55)), x = side * 13, y = -22.5)
        }
    parts += beard(features, isCheering)
    parts +=
        SIDES.flatMap { (name, side) ->
            listOf(
                eye(pose).placed("eye.$name", x = side * 8, y = -28.0),
                shape(
                    "brow.$name",
                    ArtShape.Capsule,
                    9.0,
                    2.5,
                    solid(hair(tones.brow)),
                    x = side * 8,
                    y = if (isCheering) -36.5 else -35.0,
                    rotation = degrees(if (side < 0) 8.0 else -8.0),
                ),
            )
        }
    parts += shape("nose", ArtShape.Ellipse, 6.0, 5.0, solid(skin(skin, AvatarSkin.Part.SHADE)), y = -23.5)
    when (glasses) {
        WornGlasses.ROUND -> parts += frames(ArtShape.Circle, height = 13.0)

        WornGlasses.SQUARE -> parts += frames(ArtShape.RoundedRectangle(2.5), height = 11.5)

        // The shades are Cool Dad's, drawn with his cap (`HeroGearArt.kt`).
        WornGlasses.NONE, WornGlasses.SHADES -> Unit
    }
    return group("head", parts)
}

// Face

private fun eye(pose: HeroPose): ArtNode =
    group(
        "eye",
        listOf(
            shape("white", ArtShape.Ellipse, 9.0, 10.0, solid(ink(HeroInk.HIGHLIGHT))),
            shape("pupil", ArtShape.Circle, 5.5, 5.5, solid(ink(HeroInk.INK)), x = pose.look),
            shape("glint", ArtShape.Circle, 1.8, 1.8, solid(ink(HeroInk.HIGHLIGHT)), x = pose.look + 1.2, y = -1.2),
        ),
        scale = ArtScale(1.0, pose.eyeScale),
    )

/** Two rims 13 wide and a bridge. */
private fun frames(
    rim: ArtShape,
    height: Double,
): ArtNode {
    val ink = ArtPaint.Stroke(ink(HeroInk.INK), ArtStroke(1.8))
    return group(
        "glasses",
        listOf(
            shape("rim.left", rim, 13.0, height, ink, x = -8.0, y = -28.0),
            shape("rim.right", rim, 13.0, height, ink, x = 8.0, y = -28.0),
            shape("bridge", ArtShape.Rectangle, 4.0, 1.8, solid(ink(HeroInk.INK)), y = -28.0),
        ),
    )
}

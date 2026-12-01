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
 * The head, with the dad's own features. [glasses] is what he wears once his archetype has had its say
 * (`HeroStyle.wornGlasses`).
 */
internal fun HeroFigureArt.head(
    pose: HeroPose,
    isCheering: Boolean,
    glasses: HeroFeatures.Glasses,
    features: HeroFeatures,
    skin: AvatarSkin,
): ArtNode {
    val hair = features.hairColor
    val parts = mutableListOf<ArtNode>()
    if (features.hair == HeroFeatures.Hair.LONG) parts += longHairBehind(hair)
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
    parts += hairOnTop(features)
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
                    solid(hair(hair)),
                    x = side * 8,
                    y = if (isCheering) -36.5 else -35.0,
                    rotation = degrees(if (side < 0) 8.0 else -8.0),
                ),
            )
        }
    parts += shape("nose", ArtShape.Ellipse, 6.0, 5.0, solid(skin(skin, AvatarSkin.Part.SHADE)), y = -23.5)
    if (glasses == HeroFeatures.Glasses.ROUND) parts += roundGlasses()
    return group("head", parts)
}

// Hair

private fun hairOnTop(features: HeroFeatures): ArtNode {
    val color = features.hairColor
    return when (features.hair) {
        HeroFeatures.Hair.SHORT, HeroFeatures.Hair.LONG -> {
            group(
                "hair",
                listOf(
                    shape("dome", ArtShape.EllipseArc(0.5, 1.0), 42.0, 26.0, solid(hair(color)), y = -39.0),
                    shape("sideburn.left", ArtShape.Capsule, 5.0, 11.0, solid(hair(color)), x = -19.0, y = -34.0),
                    shape("sideburn.right", ArtShape.Capsule, 5.0, 11.0, solid(hair(color)), x = 19.0, y = -34.0),
                ),
            )
        }

        HeroFeatures.Hair.CURLY -> {
            // Where the curls sit along the top of the head.
            val curls = listOf(-15.0 to -37.0, -7.5 to -41.5, 0.0 to -43.0, 7.5 to -41.5, 15.0 to -37.0)
            group(
                "hair",
                curls.mapIndexed { index, (x, y) ->
                    shape("curl.$index", ArtShape.Circle, 14.0, 14.0, solid(hair(color)), x = x, y = y)
                } +
                    listOf(
                        shape("curl.left", ArtShape.Circle, 7.0, 7.0, solid(hair(color)), x = -19.5, y = -32.0),
                        shape("curl.right", ArtShape.Circle, 7.0, 7.0, solid(hair(color)), x = 19.5, y = -32.0),
                    ),
            )
        }

        HeroFeatures.Hair.SHAVED -> {
            // No hair to speak of: a faint shadow of it and a highlight on the scalp. The shadow is the top of the
            // head itself, so it never stands out above the scalp.
            group(
                "hair",
                listOf(
                    shape(
                        "shadow",
                        ArtShape.Circle,
                        40.0,
                        40.0,
                        solid(hair(color, 0.22)),
                        y = -24.0,
                        clip = ArtClip.Rect(0.0, 0.0, 40.0, 10.0),
                    ),
                    shape(
                        "shine",
                        ArtShape.Capsule,
                        10.0,
                        3.0,
                        solid(ink(HeroInk.HIGHLIGHT, 0.45)),
                        x = -7.0,
                        y = -41.0,
                        rotation = degrees(-18.0),
                    ),
                ),
            )
        }
    }
}

/** Down to the jaw on both sides of the face, behind the head, so it shows under every hat. */
private fun longHairBehind(color: HeroFeatures.HairColor): ArtNode =
    shape(
        "hair.back",
        ArtShape.RoundedRectangle(12.0),
        48.0,
        36.0,
        gradient(hair(color), hair(color, 0.9)),
        y = -28.0,
    )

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

private fun roundGlasses(): ArtNode {
    val rim = ArtPaint.Stroke(ink(HeroInk.INK), ArtStroke(1.8))
    return group(
        "glasses",
        listOf(
            shape("rim.left", ArtShape.Circle, 13.0, 13.0, rim, x = -8.0, y = -28.0),
            shape("rim.right", ArtShape.Circle, 13.0, 13.0, rim, x = 8.0, y = -28.0),
            shape("bridge", ArtShape.Rectangle, 4.0, 1.8, solid(ink(HeroInk.INK)), y = -28.0),
        ),
    )
}

private fun beard(
    features: HeroFeatures,
    isCheering: Boolean,
): ArtNode {
    val color = features.hairColor
    val parts = mutableListOf<ArtNode>()
    when (features.beard) {
        HeroFeatures.Beard.FULL -> {
            parts += jaw(color, height = 18.0)
            parts += shape("moustache", ArtShape.Capsule, 19.0, 6.0, solid(hair(color)), y = -20.0)
        }

        HeroFeatures.Beard.SHORT -> {
            // Up to the top of the smile (y -17), so the whole smile sits on the beard.
            parts += jaw(color, height = 14.0)
            parts += shape("moustache", ArtShape.Capsule, 15.0, 4.0, solid(hair(color)), y = -19.5)
        }

        HeroFeatures.Beard.NONE -> {
            Unit
        }
    }
    parts += mouth(isCheering, hasBeard = features.beard != HeroFeatures.Beard.NONE)
    return group("beard", parts)
}

/** The bottom of the face, [height] high, in the hair's colour. */
private fun jaw(
    color: HeroFeatures.HairColor,
    height: Double,
): ArtNode =
    shape(
        "jaw",
        ArtShape.Circle,
        40.0,
        40.0,
        gradient(hair(color), hair(color, 0.85)),
        y = -24.0,
        clip = ArtClip.Rect(0.0, 40 - height, 40.0, height),
    )

/** The inner mouth is always there, transparent at rest, so the cheer's spring fades it in. */
private fun mouth(
    isCheering: Boolean,
    hasBeard: Boolean,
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
    // Without a beard behind it, a white smile needs an outline to read on skin.
    if (!hasBeard) parts += shape("outline", mouth, 12.0, 9.0, ArtPaint.Stroke(ink(HeroInk.INK), ArtStroke(1.0)))
    return group("mouth", parts, y = if (hasBeard) -12.5 else -14.0)
}

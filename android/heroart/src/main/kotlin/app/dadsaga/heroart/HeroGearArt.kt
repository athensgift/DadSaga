@file:Suppress("MagicNumber") // iOS's design units, verbatim; the golden checks each.

package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtEffect
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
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

// What makes each dad recognisable: what he wears on his head, on his back and holds in his hand. iOS's
// `HeroGear.swift`.

internal fun HeroFigureArt.headgear(
    style: HeroStyle,
    pose: HeroPose,
    features: HeroFeatures,
): ArtNode? =
    when (style) {
        HeroStyle.HERO -> if (features.hair == HeroFeatures.Hair.SHAVED) null else quiff(features.hairColor, pose.sway)
        HeroStyle.COOL -> capAndShades(pose.glow)
        HeroStyle.STRONG -> headband(pose.sway)
        HeroStyle.SMART -> idea(pose.glow)
        HeroStyle.CHEF -> toque(pose.sway)
        HeroStyle.FIXER -> hardHat()
    }

private fun quiff(
    color: HeroFeatures.HairColor,
    sway: Double,
): ArtNode =
    shape(
        "quiff",
        ArtShape.Ellipse,
        20.0,
        11.0,
        solid(hair(color)),
        x = 5.0,
        y = -51.0,
        rotation = degrees(-18 + sway * 0.5),
    )

private fun capAndShades(glow: Double): ArtNode {
    val lenses =
        listOf("left" to -8.0, "right" to 8.0).map { (name, side) ->
            group(
                "lens.$name",
                listOf(
                    shape("lens", ArtShape.RoundedRectangle(3.5), 13.0, 10.0, solid(ink(HeroInk.INK))),
                    // Was the lens's `overlay(alignment: .topLeading)`: the 5 × 1.5 glint's centre at (-4, -4.25)
                    // from the 13 × 10 lens's, then offset by (2, 3).
                    shape(
                        "glint",
                        ArtShape.Capsule,
                        5.0,
                        1.5,
                        solid(ink(HeroInk.HIGHLIGHT, 0.35 + 0.3 * glow)),
                        x = -2.0,
                        y = -1.25,
                        rotation = degrees(-30.0),
                    ),
                ),
                x = side,
                y = -28.0,
            )
        }
    return group(
        "cap",
        listOf(
            shape(
                "dome",
                ArtShape.EllipseArc(0.5, 1.0),
                45.0,
                30.0,
                gradient(ink(HeroInk.PURPLE), ink(HeroInk.PURPLE_SHADE)),
                y = -40.0,
            ),
            shape("brim", ArtShape.Capsule, 46.0, 4.0, solid(ink(HeroInk.PURPLE_SHADE)), y = -40.0),
            shape("button", ArtShape.Circle, 4.0, 4.0, solid(ink(HeroInk.HIGHLIGHT)), y = -54.0),
        ) + lenses + shape("bridge", ArtShape.Rectangle, 6.0, 2.0, solid(ink(HeroInk.INK)), y = -30.0),
    )
}

private fun headband(sway: Double): ArtNode {
    val tails =
        listOf(-12.0, 14.0).mapIndexed { index, tilt ->
            // Anchored at the top of the 4 × 13 tail.
            shape(
                "tail.$index",
                ArtShape.Capsule,
                4.0,
                13.0,
                solid(ink(HeroInk.GOLD)),
                x = -22.0,
                y = -33.0,
                rotation = degrees(tilt + sway * 2, y = -6.5),
            )
        }
    return group("headband", tails + shape("band", ArtShape.Capsule, 44.0, 6.0, solid(ink(HeroInk.GOLD)), y = -39.0))
}

/** Smart Dad's glasses are on his face (`head`); the bulb is his own. */
private fun idea(glow: Double): ArtNode =
    ArtNode(
        part = "bulb",
        content = ArtContent.Symbol("lightbulb.fill", 15.0, ink(HeroInk.GOLD)),
        offset = ArtVector(0.0, -66.0),
        opacity = 0.35 + 0.65 * glow,
        effects = listOf(ArtEffect.Glow(ink(HeroInk.GOLD, 0.8 * glow), 6 * glow)),
    )

private fun toque(sway: Double): ArtNode {
    val puffs =
        listOf("left" to -11.0, "middle" to 0.0, "right" to 11.0).map { (name, side) ->
            shape(
                "puff.$name",
                ArtShape.Circle,
                19.0,
                19.0,
                gradient(ink(HeroInk.CHEF), ink(HeroInk.CHEF_SHADE)),
                x = side,
                y = if (side == 0.0) -61.0 else -57.0,
            )
        }
    return group(
        "toque",
        puffs +
            listOf(
                shape(
                    "band",
                    ArtShape.RoundedRectangle(3.0),
                    36.0,
                    13.0,
                    gradient(ink(HeroInk.CHEF), ink(HeroInk.CHEF_SHADE)),
                    y = -45.0,
                ),
                shape(
                    "band.edge",
                    ArtShape.RoundedRectangle(3.0),
                    36.0,
                    13.0,
                    ArtPaint.Stroke(ink(HeroInk.CHEF_SHADE), ArtStroke(1.0)),
                    y = -45.0,
                ),
            ),
        // Was anchored at the bottom of the toque's stack, 36 × 19 (the widest and tallest of its parts, centred), so
        // 9.5 below its centre: not the band's bottom edge.
        rotation = degrees(sway * 0.4, y = 9.5),
    )
}

private fun hardHat(): ArtNode =
    group(
        "hardHat",
        listOf(
            shape(
                "dome",
                ArtShape.EllipseArc(0.5, 1.0),
                46.0,
                34.0,
                gradient(ink(HeroInk.GOLD), ink(HeroInk.ORANGE)),
                y = -40.0,
            ),
            shape("shine", ArtShape.RoundedRectangle(2.0), 5.0, 14.0, solid(ink(HeroInk.HIGHLIGHT, 0.45)), y = -49.0),
            shape("brim", ArtShape.Capsule, 53.0, 5.0, solid(ink(HeroInk.GOLD)), y = -39.5),
        ),
    )

/** Drawn behind the body. Only Super Dad wears a cape, anchored at the top of its 62 × 58 frame. */
internal fun HeroFigureArt.backGear(
    style: HeroStyle,
    sway: Double,
): ArtNode? =
    if (style != HeroStyle.HERO) {
        null
    } else {
        shape(
            "cape",
            ArtShape.Trapezoid(0.55),
            62.0,
            58.0,
            gradient(ink(HeroInk.GOLD), ink(HeroInk.ORANGE)),
            y = 25.0,
            rotation = degrees(sway * 1.4, y = -29.0),
        )
    }

/** What the dad holds in his right hand, laid out around the hand's centre. */
internal fun HeroFigureArt.heldItem(
    style: HeroStyle,
    sway: Double,
): ArtNode? =
    when (style) {
        HeroStyle.HERO -> null
        HeroStyle.COOL -> skateboard(sway)
        HeroStyle.STRONG -> dumbbell()
        HeroStyle.SMART -> book(sway)
        HeroStyle.CHEF -> spatula(sway)
        HeroStyle.FIXER -> wrench(sway)
    }

private fun skateboard(sway: Double): ArtNode =
    group(
        "skateboard",
        listOf(
            shape("wheel.top", ArtShape.Circle, 6.0, 6.0, solid(ink(HeroInk.INK)), x = 6.0, y = -17.0),
            shape("wheel.bottom", ArtShape.Circle, 6.0, 6.0, solid(ink(HeroInk.INK)), x = 6.0, y = 17.0),
            shape("deck", ArtShape.Capsule, 10.0, 50.0, gradient(ink(HeroInk.WOOD), ink(HeroInk.LEATHER))),
            shape("stripe", ArtShape.Capsule, 2.5, 34.0, solid(ink(HeroInk.GOLD))),
        ),
        x = 5.0,
        y = 7.0,
        // Anchored at the bottom of the 10 × 50 board.
        rotation = degrees(4 + sway * 0.3, y = 25.0),
    )

/** Was an `HStack(spacing: 0)` of 7, 12 and 7: 26 wide. */
private fun dumbbell(): ArtNode =
    group(
        "dumbbell",
        listOf(
            shape("weight.left", ArtShape.RoundedRectangle(2.0), 7.0, 15.0, solid(ink(HeroInk.INK)), x = -9.5),
            shape("bar", ArtShape.Rectangle, 12.0, 4.0, solid(ink(HeroInk.STEEL))),
            shape("weight.right", ArtShape.RoundedRectangle(2.0), 7.0, 15.0, solid(ink(HeroInk.INK)), x = 9.5),
        ),
    )

private fun book(sway: Double): ArtNode =
    group(
        "book",
        listOf(
            shape(
                "cover",
                ArtShape.RoundedRectangle(2.0),
                16.0,
                20.0,
                gradient(ink(HeroInk.BLUE), ink(HeroInk.NAVY_SHADE)),
            ),
            // Was an `overlay(alignment: .trailing)` padded by 1 on the trailing side: 8 − 1 − 1.25 from the 16-wide
            // cover's centre.
            shape("pages", ArtShape.Rectangle, 2.5, 17.0, solid(ink(HeroInk.CHEF)), x = 5.75),
            shape("label", ArtShape.Capsule, 7.0, 2.0, solid(ink(HeroInk.GOLD)), x = -1.5, y = -4.0),
        ),
        x = 3.0,
        y = 3.0,
        rotation = degrees(sway * 0.5),
    )

/** Was a `VStack(spacing: -1)` of the head (12 × 14) and the handle (3.5 × 26): 39 high, anchored at the bottom. */
private fun spatula(sway: Double): ArtNode =
    group(
        "spatula",
        listOf(
            group(
                "blade",
                listOf(
                    shape(
                        "plate",
                        ArtShape.RoundedRectangle(2.0),
                        12.0,
                        14.0,
                        gradient(ink(HeroInk.STEEL), ink(HeroInk.STEEL_SHADE)),
                    ),
                    // Was an `HStack(spacing: 2.5)` of two 1.5-wide slots.
                    shape("slot.left", ArtShape.Capsule, 1.5, 8.0, solid(ink(HeroInk.INK, 0.35)), x = -2.0),
                    shape("slot.right", ArtShape.Capsule, 1.5, 8.0, solid(ink(HeroInk.INK, 0.35)), x = 2.0),
                ),
                y = -12.5,
            ),
            shape("handle", ArtShape.Capsule, 3.5, 26.0, solid(ink(HeroInk.WOOD)), y = 6.5),
        ),
        y = -14.0,
        rotation = degrees(8 + sway * 1.5, y = 19.5),
    )

/** Was a `VStack(spacing: -3)` of the head (14) and the handle (5 × 26): 37 high, anchored at the bottom. */
private fun wrench(sway: Double): ArtNode =
    group(
        "wrench",
        listOf(
            group(
                "head",
                listOf(
                    shape(
                        "head",
                        ArtShape.Circle,
                        14.0,
                        14.0,
                        gradient(ink(HeroInk.STEEL), ink(HeroInk.STEEL_SHADE)),
                    ),
                    // Was an `overlay(alignment: .top)`: the 5 × 7 jaw's centre 3.5 below the head's top.
                    shape("jaw", ArtShape.Rectangle, 5.0, 7.0, solid(ink(HeroInk.INK, 0.55)), y = -3.5),
                ),
                y = -11.5,
            ),
            shape(
                "handle",
                ArtShape.Capsule,
                5.0,
                26.0,
                gradient(ink(HeroInk.STEEL), ink(HeroInk.STEEL_SHADE)),
                y = 5.5,
            ),
        ),
        y = -14.0,
        rotation = degrees(8 + sway * 1.5, y = 18.5),
    )

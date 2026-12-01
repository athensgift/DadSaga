@file:Suppress("MagicNumber") // iOS's design units, verbatim; the golden checks each.

package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtClip
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.gradient
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.skin
import app.dadsaga.heroart.art.solid

// The torso, dressed for each dad archetype: iOS's `HeroOutfits.swift`.

/** The neck, then the outfit, which breathes about its centre. */
internal fun HeroFigureArt.torso(
    style: HeroStyle,
    breath: Double,
    skin: AvatarSkin,
): ArtNode {
    val outfit =
        when (style) {
            HeroStyle.HERO -> superSuit(style)
            HeroStyle.COOL -> hoodie(style)
            HeroStyle.STRONG -> tankTop(style, skin)
            HeroStyle.SMART -> vestAndTie(style)
            HeroStyle.CHEF -> chefJacket(style)
            HeroStyle.FIXER -> overalls(style)
        }
    return group(
        "torso",
        listOf(
            shape("neck", ArtShape.Rectangle, 12.0, 8.0, solid(skin(skin, AvatarSkin.Part.SHADE)), y = -6.0),
            group("outfit", outfit, scale = ArtScale(breath, breath)),
        ),
    )
}

/**
 * An original crest (a gold shield with "D" for Dad), not any existing superhero's logo (ADR-0033). The letter is
 * drawn, not text: a letter would be read and measured as text although it is part of the art.
 */
private fun superSuit(style: HeroStyle): List<ArtNode> =
    listOf(
        base(style),
        group(
            "crest",
            listOf(
                shape("shield", ArtShape.Shield, 21.0, 21.0, gradient(ink(HeroInk.GOLD), ink(HeroInk.ORANGE))),
                shape(
                    "shield.edge",
                    ArtShape.Shield,
                    21.0,
                    21.0,
                    ArtPaint.Stroke(ink(HeroInk.HIGHLIGHT), ArtStroke(1.5)),
                ),
                shape(
                    "letter",
                    ArtShape.CrestLetter,
                    7.0,
                    8.0,
                    ArtPaint.Stroke(
                        ink(HeroInk.HIGHLIGHT),
                        ArtStroke(2.2, ArtStroke.Cap.ROUND, ArtStroke.Join.ROUND),
                    ),
                    y = -1.5,
                ),
            ),
            y = 8.0,
        ),
        shape("belt", ArtShape.Capsule, 40.0, 5.0, solid(ink(HeroInk.GOLD)), y = 25.0),
    )

private fun hoodie(style: HeroStyle): List<ArtNode> =
    listOf(
        base(style),
        shape("pocket", ArtShape.RoundedRectangle(4.0), 24.0, 9.0, solid(ink(HeroInk.PURPLE_SHADE)), y = 23.0),
        shape("hood", ArtShape.Ellipse, 34.0, 12.0, solid(ink(HeroInk.PURPLE_SHADE)), y = -2.0),
        shape("string.left", ArtShape.Capsule, 1.5, 11.0, solid(ink(HeroInk.HIGHLIGHT)), x = -4.0, y = 7.0),
        shape("string.right", ArtShape.Capsule, 1.5, 11.0, solid(ink(HeroInk.HIGHLIGHT)), x = 4.0, y = 7.0),
        // Headphones resting around the neck.
        shape(
            "headphones",
            ArtShape.EllipseArc(0.0, 0.5),
            30.0,
            12.0,
            ArtPaint.Stroke(ink(HeroInk.INK), ArtStroke(3.0)),
            y = -4.0,
        ),
        shape("earcup.left", ArtShape.RoundedRectangle(3.0), 7.0, 10.0, solid(ink(HeroInk.INK)), x = -15.0, y = -3.0),
        shape("earcup.right", ArtShape.RoundedRectangle(3.0), 7.0, 10.0, solid(ink(HeroInk.INK)), x = 15.0, y = -3.0),
    )

private fun tankTop(
    style: HeroStyle,
    skin: AvatarSkin,
): List<ArtNode> =
    listOf(
        shape(
            "chest",
            ArtShape.RoundedRectangle(14.0),
            46.0,
            40.0,
            gradient(skin(skin, AvatarSkin.Part.BASE), skin(skin, AvatarSkin.Part.SHADE)),
            y = 14.0,
        ),
        shape(
            "tank",
            ArtShape.Trapezoid(0.5),
            42.0,
            37.0,
            style.fabric,
            y = 15.5,
            clip = ArtClip.Shape(ArtShape.RoundedRectangle(8.0)),
        ),
        ArtNode(
            part = "bolt",
            content = ArtContent.Symbol("bolt.fill", 11.0, ink(HeroInk.GOLD)),
            offset = ArtVector(0.0, 14.0),
        ),
    )

private fun vestAndTie(style: HeroStyle): List<ArtNode> =
    listOf(
        base(style),
        shape(
            "shirt",
            ArtShape.Trapezoid(0.0),
            18.0,
            20.0,
            solid(ink(HeroInk.CHEF)),
            y = 4.0,
            rotation = degrees(180.0),
        ),
        shape("tie", ArtShape.Capsule, 4.5, 15.0, solid(ink(HeroInk.ORANGE)), y = 5.0),
        shape("knot", ArtShape.Circle, 6.0, 6.0, solid(ink(HeroInk.CAPE_SHADE)), y = -3.0),
        shape("button.0", ArtShape.Circle, 2.8, 2.8, solid(ink(HeroInk.GOLD)), y = 19.0),
        shape("button.1", ArtShape.Circle, 2.8, 2.8, solid(ink(HeroInk.GOLD)), y = 26.0),
        shape("pocket", ArtShape.RoundedRectangle(1.0), 8.0, 7.0, solid(ink(HeroInk.GREEN_SHADE)), x = 12.0, y = 12.0),
        shape("pen", ArtShape.Capsule, 2.0, 8.0, solid(ink(HeroInk.BLUE)), x = 12.0, y = 8.0),
    )

private fun chefJacket(style: HeroStyle): List<ArtNode> {
    val buttons =
        listOf("left" to -6.0, "right" to 6.0).flatMap { (name, side) ->
            listOf(8.0, 16.0, 24.0).mapIndexed { index, height ->
                shape("button.$name.$index", ArtShape.Circle, 2.8, 2.8, solid(ink(HeroInk.CLOTH)), x = side, y = height)
            }
        }
    return listOf(
        base(style),
        shape(
            "seam",
            ArtShape.RoundedRectangle(13.0),
            40.0,
            40.0,
            ArtPaint.Stroke(ink(HeroInk.CHEF_SHADE), ArtStroke(1.0)),
            y = 14.0,
        ),
    ) + buttons +
        shape(
            "scarf",
            ArtShape.Trapezoid(0.0),
            18.0,
            11.0,
            gradient(ink(HeroInk.ORANGE), ink(HeroInk.CAPE_SHADE)),
            y = -0.5,
            rotation = degrees(180.0),
        )
}

private fun overalls(style: HeroStyle): List<ArtNode> {
    val straps =
        listOf("left" to -9.0, "right" to 9.0).flatMap { (name, side) ->
            listOf(
                shape("strap.$name", ArtShape.Capsule, 5.0, 18.0, solid(ink(HeroInk.BLUE)), x = side, y = 2.0),
                shape("buckle.$name", ArtShape.Circle, 3.5, 3.5, solid(ink(HeroInk.GOLD)), x = side, y = 9.0),
            )
        }
    return listOf(base(style)) + straps +
        listOf(
            shape(
                "bib",
                ArtShape.RoundedRectangle(4.0),
                30.0,
                25.0,
                gradient(ink(HeroInk.BLUE), ink(HeroInk.NAVY_SHADE)),
                y = 21.5,
            ),
            shape("pocket", ArtShape.RoundedRectangle(2.0), 13.0, 8.0, solid(ink(HeroInk.NAVY_SHADE)), y = 16.0),
            shape("belt", ArtShape.Rectangle, 40.0, 5.0, solid(ink(HeroInk.LEATHER)), y = 29.0),
            shape("pouch", ArtShape.RoundedRectangle(2.0), 9.0, 10.0, solid(ink(HeroInk.WOOD)), x = -13.0, y = 32.0),
        )
}

private fun base(style: HeroStyle): ArtNode =
    shape("garment", ArtShape.RoundedRectangle(13.0), 40.0, 40.0, style.fabric, y = 14.0)

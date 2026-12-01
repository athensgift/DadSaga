@file:Suppress("MagicNumber") // iOS's design units, verbatim; the golden checks each.

package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.solid

// The items' slots, in the figure's design canvas: iOS's `HeroItems.swift`.

/**
 * An item as the avatar wears it: simplified, with a cartoon outline (four hard ink shadows) and, for a legendary one,
 * a gold glow pulsing with [glow], and a sparkle. The steam is drawn apart, so the outline doesn't turn it into solid
 * bars.
 */
internal fun HeroFigureArt.wornItem(
    item: HeroItem,
    glow: Double,
): ArtNode = HeroItemArt.worn(item, glow, outline = 0.7, sparkleAt = sparkle(item))

private fun sparkle(item: HeroItem): ArtVector =
    when (item) {
        HeroItem.BURP_CLOTH_GOLD -> ArtVector(8.0, -7.0)
        HeroItem.THERMOS -> ArtVector(7.0, -12.0)
        HeroItem.BLOCKS -> ArtVector(7.0, -8.0)
        HeroItem.MEGA_BAG -> ArtVector(11.0, -9.0)
        else -> ArtVector.ZERO
    }

internal fun HeroFigureArt.shoulderItem(
    item: HeroItem,
    glow: Double,
): ArtNode = wornItem(item, glow).placed("shoulderItem", x = -23.0, y = 9.0).copy(rotation = degrees(-28.0))

/**
 * Drawn on the left hand, upright whatever the arm does. The mug is held by the handle, so the cup sits outside the
 * hand and reads at a glance.
 */
internal fun HeroFigureArt.leftHandItem(
    item: HeroItem,
    glow: Double,
): ArtNode =
    wornItem(item, glow).placed(
        "leftHandItem",
        x = if (item == HeroItem.MUG) -8.0 else -7.0,
        y = if (item == HeroItem.MUG) 2.0 else 0.0,
    )

internal fun HeroFigureArt.groundItem(
    item: HeroItem,
    glow: Double,
): ArtNode = wornItem(item, glow).placed("groundItem", x = -45.0, y = if (item == HeroItem.DUCK) 60.0 else 58.0)

/**
 * A crossbody bag: the strap runs across the chest from the right shoulder, the bag hangs on the left hip, clear of the
 * right hand's archetype item.
 */
internal fun HeroFigureArt.hipItem(
    item: HeroItem,
    glow: Double,
): ArtNode =
    group(
        "hipItem",
        listOf(
            group(
                "strap",
                listOf(
                    shape("strap", ArtShape.Capsule, 3.0, 44.0, solid(ink(HeroInk.CLOTH))),
                    shape(
                        "strap.edge",
                        ArtShape.Capsule,
                        3.0,
                        44.0,
                        ArtPaint.StrokeBorder(ink(HeroInk.INK, 0.3), ArtStroke(0.6)),
                    ),
                ),
                x = 3.0,
                y = 17.0,
                rotation = degrees(47.0),
            ),
            wornItem(item, glow).placed("bag", x = -13.0, y = if (item == HeroItem.MEGA_BAG) 38.0 else 37.0),
        ),
    )

/** One medal per boss defeated, in a column on the left of the chest; four at most. */
internal fun HeroFigureArt.medals(count: Int): ArtNode {
    val colors = listOf(HeroInk.GOLD, HeroInk.STEEL, HeroInk.ORANGE, HeroInk.BLUE)
    return group(
        "medals",
        colors.take(maxOf(0, count)).mapIndexed { index, color ->
            group(
                "medal.$index",
                listOf(
                    shape("ribbon", ArtShape.Capsule, 3.0, 4.0, solid(ink(HeroInk.TEAL)), y = -3.0),
                    shape("disc", ArtShape.Circle, 5.0, 5.0, solid(ink(color))),
                    shape(
                        "rim",
                        ArtShape.Circle,
                        5.0,
                        5.0,
                        ArtPaint.StrokeBorder(ink(HeroInk.INK, 0.25), ArtStroke(0.6)),
                    ),
                ),
                x = -14.5,
                y = 2 + index.toDouble() * 7,
            )
        },
    )
}

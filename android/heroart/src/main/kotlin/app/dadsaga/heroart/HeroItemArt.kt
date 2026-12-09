package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtColor
import app.dadsaga.heroart.art.ArtEffect
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtSize
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.gradient
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.solid
import app.dadsaga.heroart.art.text
import app.dadsaga.heroart.art.textSecondary

/**
 * One item drawn centred on its own small canvas: iOS's `HeroItemArt`. The same drawing serves the avatar, simplified
 * and outlined, and the wardrobe's icon, with extra detail (ADR-0108 §6).
 */
@Suppress("MagicNumber") // iOS's design units, verbatim; the goldens check each.
internal object HeroItemArt {
    /** The canvas every item fits in, so icons line up. */
    val CANVAS = ArtSize(24.0, 24.0)

    /** The wardrobe's icon: detailed, with the steam at its fullest and a legendary item's glow part way. */
    fun icon(item: HeroItem): ArtNode =
        worn(item, glow = 1.0, outline = 0.45, sparkleAt = ArtVector(10.0, -10.0), detailed = true, tierGlow = 0.6)

    /** The steam, then the outlined item with its tier's glow ([tierGlow], [glow] unless given), then a sparkle. */
    fun worn(
        item: HeroItem,
        glow: Double,
        outline: Double,
        sparkleAt: ArtVector,
        detailed: Boolean = false,
        tierGlow: Double = glow,
    ): ArtNode {
        val art =
            item(
                item,
                detailed,
            ).copy(part = "art", effects = listOf(ArtEffect.Outline(outline, ink(HeroInk.INK, 0.75))))
        val steam = listOfNotNull(steam(item, glow))
        if (item.tier != HeroItem.Tier.LEGENDARY) return group("worn", steam + art)
        val glowing =
            art.copy(
                effects =
                    art.effects + ArtEffect.Glow(ink(HeroInk.GOLD, 0.45 + 0.45 * tierGlow), 2.5 + 2 * tierGlow),
            )
        val sparkle =
            shape(
                "sparkle",
                ArtShape.Sparkle,
                5.0,
                5.0,
                solid(ink(HeroInk.GOLD)),
                x = sparkleAt.x,
                y = sparkleAt.y,
                scale = ArtScale(0.75 + 0.35 * tierGlow, 0.75 + 0.35 * tierGlow),
            )
        return group("worn", steam + glowing + sparkle)
    }

    /**
     * The item alone. [detailed] adds the small details that only read at icon size: stitching, letters, buckles,
     * highlights.
     */
    fun item(
        item: HeroItem,
        detailed: Boolean = false,
    ): ArtNode =
        when (item) {
            HeroItem.BURP_CLOTH, HeroItem.BURP_CLOTH_GOLD -> {
                burpCloth(isGold = item == HeroItem.BURP_CLOTH_GOLD, detailed)
            }

            HeroItem.MUG -> {
                mug(detailed)
            }

            HeroItem.THERMOS -> {
                thermos(detailed)
            }

            HeroItem.DUCK -> {
                duck(detailed)
            }

            HeroItem.BLOCKS -> {
                blocks(detailed)
            }

            HeroItem.DIAPER_BAG, HeroItem.MEGA_BAG -> {
                bag(isMega = item == HeroItem.MEGA_BAG, detailed)
            }
        }

    /** Steam over hot drinks, drawn apart from the item so the outline doesn't turn it into solid bars. */
    fun steam(
        item: HeroItem,
        glow: Double,
    ): ArtNode? =
        when (item) {
            HeroItem.MUG -> steam(offsets = listOf(-2.5, 2.5), top = -11.0, opacity = 0.3 + 0.3 * glow)
            HeroItem.THERMOS -> steam(offsets = listOf(-1.5, 1.5), top = -16.0, opacity = 0.35 * glow)
            else -> null
        }

    private fun steam(
        offsets: List<Double>,
        top: Double,
        opacity: Double,
    ): ArtNode =
        group(
            "steam",
            listOf("left", "right").zip(offsets).map { (name, side) ->
                shape("puff.$name", ArtShape.Capsule, 1.5, 5.0, solid(textSecondary(opacity)), x = side, y = top)
            },
        )

    private val INK: ArtColor = ink(HeroInk.INK, 0.45)

    private fun burpCloth(
        isGold: Boolean,
        detailed: Boolean,
    ): ArtNode {
        val trim = if (isGold) ink(HeroInk.GOLD) else ink(HeroInk.BLUE, 0.6)
        val parts = mutableListOf<ArtNode>()
        if (isGold) {
            // Fringe on both ends: the legendary cloth has a different outline, not just a different colour.
            for ((name, side) in listOf("left" to -1.0, "right" to 1.0)) {
                for ((index, row) in listOf(-2.6, 0.0, 2.6).withIndex()) {
                    parts +=
                        shape(
                            "fringe.$name.$index",
                            ArtShape.Capsule,
                            3.0,
                            1.3,
                            solid(ink(HeroInk.GOLD)),
                            x = side * 9,
                            y = row,
                        )
                }
            }
        }
        parts += shape("cloth", ArtShape.RoundedRectangle(3.0), 15.0, 9.0, solid(ink(HeroInk.HIGHLIGHT)))
        // Was a `VStack(spacing: 2)` of two 1.5-high stripes, padded by 2 on each side of the 15-wide cloth.
        parts += shape("stripe.top", ArtShape.Capsule, 11.0, 1.5, solid(trim), y = -1.75)
        parts += shape("stripe.bottom", ArtShape.Capsule, 11.0, 1.5, solid(trim), y = 1.75)
        if (detailed) {
            parts +=
                shape(
                    "stitching",
                    ArtShape.RoundedRectangle(2.0),
                    12.6,
                    6.6,
                    ArtPaint.StrokeBorder(ink(HeroInk.CHEF_SHADE), ArtStroke(0.5, dash = listOf(1.0, 1.0))),
                )
        }
        parts +=
            shape(
                "edge",
                ArtShape.RoundedRectangle(3.0),
                15.0,
                9.0,
                ArtPaint.StrokeBorder(if (isGold) ink(HeroInk.GOLD) else ink(HeroInk.CHEF_SHADE), ArtStroke(1.0)),
            )
        return group(if (isGold) "burpClothGold" else "burpCloth", parts)
    }

    private fun mug(detailed: Boolean): ArtNode {
        val parts =
            mutableListOf(
                shape(
                    "handle",
                    ArtShape.Circle,
                    7.0,
                    7.0,
                    ArtPaint.Stroke(ink(HeroInk.CHEF_SHADE), ArtStroke(2.4)),
                    x = 6.5,
                ),
                shape(
                    "cup",
                    ArtShape.RoundedRectangle(2.5),
                    13.0,
                    14.0,
                    gradient(ink(HeroInk.HIGHLIGHT), ink(HeroInk.CHEF_SHADE)),
                ),
                shape(
                    "cup.edge",
                    ArtShape.RoundedRectangle(2.5),
                    13.0,
                    14.0,
                    ArtPaint.StrokeBorder(INK, ArtStroke(0.8)),
                ),
                shape("band", ArtShape.Capsule, 13.0, 3.0, solid(ink(HeroInk.TEAL)), y = 1.0),
            )
        if (detailed) {
            parts += shape("coffee", ArtShape.Ellipse, 10.0, 2.0, solid(ink(HeroInk.WOOD)), y = -6.0)
            parts += shape("shine", ArtShape.Capsule, 1.4, 6.0, solid(ink(HeroInk.HIGHLIGHT)), x = -4.0, y = 1.0)
        }
        return group("mug", parts)
    }

    /** Tall and narrow with a cup-lid on top: a different silhouette from the mug it replaces. */
    private fun thermos(detailed: Boolean): ArtNode {
        val parts =
            mutableListOf(
                shape(
                    "body",
                    ArtShape.RoundedRectangle(2.5),
                    9.0,
                    19.0,
                    gradient(ink(HeroInk.STEEL), ink(HeroInk.STEEL_SHADE)),
                    y = 1.0,
                ),
                shape(
                    "body.edge",
                    ArtShape.RoundedRectangle(2.5),
                    9.0,
                    19.0,
                    ArtPaint.StrokeBorder(INK, ArtStroke(0.8)),
                    y = 1.0,
                ),
                shape("lid", ArtShape.RoundedRectangle(1.5), 10.0, 4.0, solid(ink(HeroInk.GOLD)), y = -9.0),
                shape("cap", ArtShape.RoundedRectangle(1.0), 6.0, 2.5, solid(ink(HeroInk.STEEL_SHADE)), y = -12.0),
                shape("band", ArtShape.Capsule, 9.0, 1.6, solid(ink(HeroInk.GOLD)), y = 6.0),
            )
        if (detailed) {
            parts +=
                shape("shine", ArtShape.Capsule, 1.4, 11.0, solid(ink(HeroInk.HIGHLIGHT, 0.8)), x = -2.5, y = 0.0)
            parts += shape("band.upper", ArtShape.Capsule, 9.0, 1.2, solid(ink(HeroInk.GOLD)), y = 3.0)
        }
        return group("thermos", parts)
    }

    private fun duck(detailed: Boolean): ArtNode {
        val parts =
            mutableListOf(
                shape("body", ArtShape.Ellipse, 14.0, 9.0, solid(ink(HeroInk.GOLD))),
                shape("head", ArtShape.Circle, 8.0, 8.0, solid(ink(HeroInk.GOLD)), x = 5.0, y = -5.0),
                shape("beak", ArtShape.Capsule, 4.0, 2.0, solid(ink(HeroInk.ORANGE)), x = 10.0, y = -4.5),
                shape("eye", ArtShape.Circle, 1.5, 1.5, solid(ink(HeroInk.INK)), x = 6.0, y = -6.0),
            )
        if (detailed) {
            parts += shape("wing", ArtShape.Ellipse, 7.0, 4.0, solid(ink(HeroInk.CAPE_SHADE, 0.25)), x = -1.5, y = 0.5)
            parts += shape("eye.shine", ArtShape.Circle, 0.6, 0.6, solid(ink(HeroInk.HIGHLIGHT)), x = 6.3, y = -6.3)
        }
        return group("duck", parts, x = -1.5, y = 2.0)
    }

    private fun blocks(detailed: Boolean): ArtNode =
        group(
            "blocks",
            listOf(
                block(HeroInk.ORANGE, letter = "A", detailed).placed("block.a", x = -4.5, y = 4.5),
                block(HeroInk.BLUE, letter = "B", detailed).placed("block.b", x = 4.5, y = 4.5),
                block(HeroInk.GOLD, letter = "C", detailed).placed("block.c", x = 0.0, y = -4.0),
            ),
        )

    private fun block(
        color: HeroInk,
        letter: String,
        detailed: Boolean,
    ): ArtNode {
        val parts =
            mutableListOf(
                shape("face", ArtShape.RoundedRectangle(1.5), 8.0, 8.0, solid(ink(color))),
                shape(
                    "edge",
                    ArtShape.RoundedRectangle(1.5),
                    8.0,
                    8.0,
                    ArtPaint.StrokeBorder(ink(HeroInk.INK, 0.2), ArtStroke(0.8)),
                ),
            )
        if (detailed) parts += text("letter", letter, pointSize = 5.5, color = ink(HeroInk.HIGHLIGHT))
        return group("block", parts)
    }

    private fun bag(
        isMega: Boolean,
        detailed: Boolean,
    ): ArtNode {
        val size = if (isMega) ArtSize(22.0, 18.0) else ArtSize(18.0, 15.0)
        val flapHeight = if (isMega) 8.0 else 7.0
        val parts = mutableListOf<ArtNode>()
        if (isMega) {
            // A bottle sticking out of the side pocket: the big bag carries more, and it shows.
            parts += bottle()
        }
        parts +=
            shape(
                "bag",
                ArtShape.RoundedRectangle(4.0),
                size.width,
                size.height,
                gradient(ink(HeroInk.CLOTH), ink(HeroInk.NAVY_SHADE)),
            )
        // Was the bag's `overlay(alignment: .top)`: the flap's centre half its height below the bag's top.
        parts += group("flap", flap(isMega, size.width, flapHeight, detailed), y = if (isMega) -5.0 else -4.0)
        if (isMega) {
            // Was an `overlay(alignment: .bottom)` padded by 2.5 below: the 5-high pocket's centre 5 above the
            // 18-high bag's bottom.
            parts += shape("pocket", ArtShape.RoundedRectangle(2.0), 11.0, 5.0, solid(ink(HeroInk.TEAL)), y = 4.0)
        }
        parts +=
            shape(
                "edge",
                ArtShape.RoundedRectangle(4.0),
                size.width,
                size.height,
                ArtPaint.StrokeBorder(if (isMega) ink(HeroInk.GOLD) else INK, ArtStroke(if (isMega) 1.2 else 0.8)),
            )
        return group(if (isMega) "megaBag" else "diaperBag", parts)
    }

    /** The bag's flap, its stitching when [detailed], and its clasp. */
    private fun flap(
        isMega: Boolean,
        width: Double,
        flapHeight: Double,
        detailed: Boolean,
    ): List<ArtNode> {
        val flap =
            mutableListOf(
                shape(
                    "flap",
                    ArtShape.UnevenRoundedRectangle(
                        topLeading = 4.0,
                        bottomLeading = 3.0,
                        bottomTrailing = 3.0,
                        topTrailing = 4.0,
                    ),
                    width,
                    flapHeight,
                    solid(ink(HeroInk.NAVY_SHADE)),
                ),
            )
        if (detailed) {
            flap +=
                shape(
                    "stitching",
                    ArtShape.UnevenRoundedRectangle(
                        topLeading = 3.0,
                        bottomLeading = 2.0,
                        bottomTrailing = 2.0,
                        topTrailing = 3.0,
                    ),
                    width - 2,
                    flapHeight - 2,
                    ArtPaint.StrokeBorder(ink(HeroInk.STEEL, 0.6), ArtStroke(0.4, dash = listOf(0.8, 0.8))),
                )
        }
        // Was the flap's `overlay(alignment: .bottom)` offset by 1: the 2.5-high clasp's centre 1.25 above the flap's
        // bottom, then 1 lower.
        flap +=
            shape(
                "clasp",
                ArtShape.Capsule,
                if (isMega) 7.0 else 5.0,
                2.5,
                solid(if (isMega) ink(HeroInk.GOLD) else ink(HeroInk.STEEL)),
                y = if (isMega) 3.75 else 3.25,
            )
        return flap
    }

    private fun bottle(): ArtNode =
        group(
            "bottle",
            listOf(
                shape("bottle", ArtShape.RoundedRectangle(1.5), 4.5, 9.0, solid(ink(HeroInk.HIGHLIGHT))),
                shape(
                    "bottle.edge",
                    ArtShape.RoundedRectangle(1.5),
                    4.5,
                    9.0,
                    ArtPaint.StrokeBorder(INK, ArtStroke(0.6)),
                ),
                // Was an `overlay(alignment: .top)` offset by -1.5: the 2-high cap's centre 3.5 above the 9-high
                // bottle's, then 1.5 more.
                shape("cap", ArtShape.Capsule, 3.0, 2.0, solid(ink(HeroInk.TEAL)), y = -5.0),
            ),
            x = -10.0,
            y = -6.0,
        )
}

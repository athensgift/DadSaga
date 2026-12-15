@file:Suppress("MagicNumber") // iOS's shares of the radius, verbatim; the golden checks each.

package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtClip
import app.dadsaga.heroart.art.ArtColor
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.solid

/**
 * A child's hair, the same for every gender (ADR-0131 §7), iOS's `ChildHair`. Parts are placed from the head's centre,
 * in shares of its [radius], so a style keeps its form as the child grows.
 */
@Suppress("TooManyFunctions") // One builder per style, as iOS's.
internal class ChildHair(
    private val style: ChildFeatures.Hair,
    private val stage: ChildStage,
    private val radius: Double,
    private val color: ArtColor,
    /** The parting of braids. */
    private val scalp: ArtColor,
    private val sway: Double,
) {
    // Behind the head

    /** Back to front; empty when the style has nothing behind the head. */
    fun behind(): List<ArtNode> =
        when (style) {
            ChildFeatures.Hair.LITTLE, ChildFeatures.Hair.SHORT, ChildFeatures.Hair.CURLY -> emptyList()

            ChildFeatures.Hair.AFRO -> afro()

            ChildFeatures.Hair.LONG -> long()

            ChildFeatures.Hair.PONYTAIL -> ponytail()

            // A toddler's are the two buns on top.
            ChildFeatures.Hair.PIGTAILS -> if (stage == ChildStage.TODDLER) emptyList() else pigtails()

            ChildFeatures.Hair.BRAIDS -> braids()
        }

    private fun afro(): List<ArtNode> {
        // Around the mass from one ear over the top to the other, in shares of the radius.
        val puffs =
            listOf(
                -1.005 to -0.146,
                -0.985 to -0.579,
                -0.781 to -0.963,
                -0.431 to -1.226,
                0.0 to -1.32,
                0.431 to -1.226,
                0.781 to -0.963,
                0.985 to -0.579,
                1.005 to -0.146,
            )
        return listOf(
            shape("afro", ArtShape.Circle, radius * 2.2, radius * 2.2, solid(color), y = -radius * 0.32),
        ) +
            puffs.mapIndexed { index, (x, y) ->
                shape(
                    "afro.$index",
                    ArtShape.Circle,
                    radius * 0.62,
                    radius * 0.62,
                    solid(color),
                    x = radius * x,
                    y = radius * y,
                )
            }
    }

    /** Round over the head, then straight down to the shoulders. */
    private fun long(): List<ArtNode> =
        listOf(
            shape("back.top", ArtShape.Circle, radius * 2 + 8, radius * 2 + 8, solid(color)),
            shape(
                "back",
                ArtShape.RoundedRectangle(radius * 0.35),
                radius * 2 + 8,
                radius * 1.15,
                solid(color),
                y = radius * 0.55,
            ),
        )

    /** Like the dad's: tied at the back, falling to one side. */
    private fun ponytail(): List<ArtNode> =
        listOf(
            shape(
                "tail.top",
                ArtShape.Ellipse,
                radius * 1.1,
                radius * 0.75,
                solid(color),
                x = radius * 0.8,
                y = -radius * 0.78,
                rotation = degrees(42.0),
            ),
            shape(
                "tail",
                ArtShape.Ellipse,
                radius * 0.6,
                radius * 1.75,
                solid(color),
                x = radius * 1.14,
                y = radius * 0.06,
                rotation = degrees(-9 + sway, y = -radius * 0.8),
            ),
        )

    private fun pigtails(): List<ArtNode> =
        SIDES.map { (name, side) ->
            shape(
                "pigtail.$name",
                ArtShape.Ellipse,
                radius * 0.58,
                radius * 1.3,
                solid(color),
                x = side * (radius + 2),
                y = radius * 0.1,
                rotation = degrees(-side * 22 + sway, y = -radius * 0.6),
            )
        }

    /** One a side, in links that narrow to the tip, with a light line where the strands cross. */
    private fun braids(): List<ArtNode> {
        val width = radius * 0.4
        val length = radius * 1.45
        val top = -radius * 0.3
        val links = 4
        val step = (length - width) / (links - 1)
        return SIDES.flatMap { (name, side) ->
            val turn = -side * 8 + sway * 0.5
            val x = side * (radius + 1)
            (0 until links).flatMap { link ->
                val down = width / 2 + link * step
                val size = width * (1.12 - link * 0.08)
                val crossing = down + step / 2
                listOfNotNull(
                    shape(
                        "braid.$name.$link",
                        ArtShape.Ellipse,
                        size,
                        step * 1.5,
                        solid(color),
                        x = x,
                        y = top + down,
                        rotation = degrees(turn, y = -down),
                    ),
                    shape(
                        "crossing.$name.$link",
                        ArtShape.Capsule,
                        size * 0.75,
                        1.1,
                        solid(ink(HeroInk.HIGHLIGHT, 0.25)),
                        x = x,
                        y = top + crossing,
                        rotation = degrees(turn, y = -crossing),
                    ).takeIf { link < links - 1 },
                )
            }
        }
    }

    // On the head

    /** Over the head, back to front. */
    fun onTop(): List<ArtNode> =
        when (style) {
            ChildFeatures.Hair.LITTLE -> {
                little()
            }

            ChildFeatures.Hair.SHORT -> {
                short()
            }

            ChildFeatures.Hair.CURLY -> {
                curls()
            }

            ChildFeatures.Hair.AFRO -> {
                listOf(cap(0.55))
            }

            ChildFeatures.Hair.LONG, ChildFeatures.Hair.PONYTAIL -> {
                listOf(cap(if (stage == ChildStage.KID) 0.9 else 0.8))
            }

            ChildFeatures.Hair.PIGTAILS -> {
                if (stage == ChildStage.TODDLER) listOf(cap(0.6)) + buns() else listOf(cap(0.8))
            }

            ChildFeatures.Hair.BRAIDS -> {
                listOf(
                    cap(0.7),
                    shape("parting", ArtShape.Capsule, 1.3, radius * 0.6, solid(scalp), y = -radius * 0.72),
                )
            }
        }

    /** A baby's curl, over the faintest shadow once he stands. */
    private fun little(): List<ArtNode> {
        if (stage == ChildStage.BABY) return listOf(curl())
        val shadow =
            shape(
                "shadow",
                ArtShape.Circle,
                radius * 2,
                radius * 2,
                solid(color.copy(opacity = 0.15)),
                clip = ArtClip.Rect(0.0, 0.0, radius * 2, radius * 0.6),
            )
        return listOf(shadow, curl())
    }

    /** Three tufts on the youngest, a fringe from the preschooler on. */
    private fun short(): List<ArtNode> =
        when (stage) {
            ChildStage.BABY, ChildStage.TODDLER -> {
                listOf(cap(0.6)) +
                    listOf(-5.0, 0.0, 5.0).mapIndexed { index, x ->
                        shape(
                            "tuft.$index",
                            ArtShape.Capsule,
                            4.0,
                            8.0,
                            solid(color),
                            x = x,
                            y = -radius - 2,
                            rotation = degrees(x * 3),
                        )
                    }
            }

            ChildStage.PRESCHOOLER, ChildStage.KID -> {
                listOf(
                    cap(if (stage == ChildStage.KID) 0.9 else 0.75),
                    shape(
                        "fringe",
                        ArtShape.Capsule,
                        radius * 1.1,
                        7.0,
                        solid(color),
                        x = -3.0,
                        y = -radius * 0.62,
                        rotation = degrees(-12.0),
                    ),
                )
            }
        }

    private fun curls(): List<ArtNode> {
        // Over the top of the head from temple to temple, in shares of the radius.
        val places =
            listOf(
                -0.846 to -0.294,
                -0.625 to -0.619,
                -0.337 to -0.797,
                0.0 to -0.86,
                0.337 to -0.797,
                0.625 to -0.619,
                0.846 to -0.294,
            )
        return listOf(cap(0.1)) +
            places.mapIndexed { index, (x, y) ->
                shape(
                    "curl.$index",
                    ArtShape.Circle,
                    radius * 0.6,
                    radius * 0.6,
                    solid(color),
                    x = radius * x,
                    y = radius * y,
                )
            }
    }

    // Pieces

    private fun curl(): ArtNode =
        shape(
            "curl",
            ArtShape.EllipseArc(0.1, 0.8),
            8.0,
            8.0,
            ArtPaint.Stroke(color, ArtStroke(2.5, ArtStroke.Cap.ROUND)),
            y = -radius + 1,
        )

    private fun buns(): List<ArtNode> =
        SIDES.map { (name, side) ->
            shape(
                "bun.$name",
                ArtShape.Circle,
                11.0,
                11.0,
                solid(color),
                x = side * (radius + 2),
                y = -radius * 0.6,
            )
        }

    /**
     * Hair covering the top of the head; [depth] is how far down the sides it reaches (0...1 of the radius). It was a
     * circle masked by a rectangle aligned to its top.
     */
    private fun cap(depth: Double): ArtNode {
        val side = radius * 2 + 3
        return shape(
            "cap",
            ArtShape.Circle,
            side,
            side,
            solid(color),
            clip = ArtClip.Rect(0.0, 0.0, side, radius * (0.55 + depth * 0.45)),
        )
    }

    private companion object {
        val SIDES = listOf("left" to -1.0, "right" to 1.0)
    }
}

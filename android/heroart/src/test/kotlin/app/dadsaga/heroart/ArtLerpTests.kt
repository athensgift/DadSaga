package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtClip
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtEffect
import app.dadsaga.heroart.art.ArtLerp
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
import app.dadsaga.heroart.art.solid
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Two descriptions blended number by number: the cheer's spring (ADR-0095 §3). */
class ArtLerpTests {
    private fun leaf(
        x: Double = 0.0,
        width: Double = 10.0,
        opacity: Double = 1.0,
        openness: Double = 0.0,
        rotation: Double? = null,
        scale: Double? = null,
        part: String = "mouth",
        shape: ArtShape = ArtShape.Mouth(openness),
    ): ArtNode =
        shape(
            part = part,
            shape = shape,
            width = width,
            height = 4.0,
            paint = solid(ink(HeroInk.INK, opacity)),
            x = x,
            opacity = opacity,
            rotation = rotation?.let { degrees(it, 0.0, -2.0) },
            scale = scale?.let { ArtScale(it, it) },
        )

    private val rest = group("body", listOf(leaf(), leaf(part = "arm", rotation = 8.0)))
    private val cheer = group("body", listOf(leaf(openness = 1.0), leaf(part = "arm", rotation = 150.0)), y = -18.0)

    @Test
    fun `given both ends, when blended at 0 and 1, then each end comes back as it was`() {
        assertEquals(rest, ArtLerp.between(rest, cheer, 0.0))
        assertEquals(cheer, ArtLerp.between(rest, cheer, 1.0))
        assertSame(rest, ArtLerp.between(rest, rest, 0.3))
        assertSame(rest, ArtLerp.between(rest, rest, 1.2))
    }

    @Test
    fun `given two leaves, when blended halfway, then every number is halfway`() {
        val from = leaf(x = 0.0, width = 10.0, opacity = 0.2, openness = 0.0, rotation = 10.0, scale = 1.0)
        val to = leaf(x = 4.0, width = 20.0, opacity = 0.6, openness = 1.0, rotation = 30.0, scale = 2.0)

        val half = ArtLerp.between(from, to, 0.5)

        assertEquals(ArtVector(2.0, 0.0), half.offset)
        assertEquals(20.0, half.rotation?.degrees)
        assertEquals(1.5, half.scale?.x)
        assertEquals(0.4, half.opacity, 1e-12)
        val content = half.content as ArtContent.Shape
        assertEquals(15.0, content.size.width)
        assertEquals(ArtShape.Mouth(0.5), content.shape)
    }

    @Test
    fun `given the spring's overshoot, when blended past 1, then numbers pass their ends but opacity and size stop`() {
        val from = leaf(x = 0.0, width = 2.0, opacity = 0.5, rotation = 0.0)
        val to = leaf(x = 10.0, width = 0.0, opacity = 1.0, rotation = 100.0)

        val over = ArtLerp.between(from, to, 1.2)

        assertEquals(12.0, over.offset.x, 1e-12)
        assertEquals(120.0, over.rotation!!.degrees, 1e-12)
        assertEquals(1.0, over.opacity)
        assertEquals(0.0, (over.content as ArtContent.Shape).size.width)
    }

    @Test
    fun `given a node with no rotation against one turned 40 degrees, when blended halfway, then it is turned 20`() {
        val half = ArtLerp.between(leaf(), leaf(rotation = 40.0), 0.5)

        assertEquals(20.0, half.rotation?.degrees)
    }

    @Test
    fun `given a part that isn't the same, when blended, then it switches at one half and is not numbers only`() {
        val from = leaf(part = "a")
        val to = leaf(part = "b")

        assertFalse(ArtLerp.differsOnlyInNumbers(from, to))
        assertSame(from, ArtLerp.between(from, to, 0.49))
        assertSame(to, ArtLerp.between(from, to, 0.5))
        assertFalse(ArtLerp.differsOnlyInNumbers(leaf(), leaf(shape = ArtShape.Capsule)))
    }

    @Test
    fun `given a group whose children did not change, when blended, then its children keep their identity`() {
        val still = leaf(part = "still")
        val from = group("g", listOf(still, leaf()), y = 0.0)
        val to = group("g", listOf(still, leaf()), y = 4.0)

        val half = ArtLerp.between(from, to, 0.5)

        assertSame(still, half.children[0])
        assertTrue(ArtLerp.differsOnlyInNumbers(rest, cheer))
    }

    @Test
    fun `given an outline, when blended, then its width blends and its colour stays`() {
        val from = leaf().copy(effects = listOf(ArtEffect.Outline(1.0, ink(HeroInk.INK))))
        val to = leaf().copy(effects = listOf(ArtEffect.Outline(3.0, ink(HeroInk.INK))))

        assertEquals(ArtEffect.Outline(2.0, ink(HeroInk.INK)), ArtLerp.between(from, to, 0.5).effects.single())
    }

    @Test
    fun `given every other number, when blended halfway, then each is halfway in its own field`() {
        fun node(k: Double) =
            ArtNode(
                part = "n",
                content =
                    ArtContent.Group(
                        listOf(
                            shape(
                                part = "corners",
                                shape = ArtShape.UnevenRoundedRectangle(k, 2 * k, 3 * k, 4 * k),
                                width = 10.0,
                                height = 10.0,
                                paint = gradient(ink(HeroInk.INK, 0.2 * k), ink(HeroInk.GOLD, 0.1 * k)),
                                clip = ArtClip.Rect(k, 2 * k, 3 * k, 4 * k),
                            ),
                            shape(
                                part = "stroke",
                                shape = ArtShape.EllipseArc(0.1 * k, 0.5 * k),
                                width = 10.0,
                                height = 10.0,
                                paint = ArtPaint.Stroke(ink(HeroInk.INK), ArtStroke(k)),
                            ),
                            ArtNode("symbol", ArtContent.Symbol("star.fill", 10 * k, ink(HeroInk.GOLD))),
                        ),
                    ),
                scale = if (k == 0.0) null else ArtScale(2.0, 2.0, ArtVector(4.0, 0.0)),
                effects = listOf(ArtEffect.Glow(ink(HeroInk.GOLD), 2 * k)),
            )

        val half = ArtLerp.between(node(0.0), node(2.0), 0.5)

        assertEquals(node(1.0).content, half.content)
        assertEquals(ArtEffect.Glow(ink(HeroInk.GOLD), 2.0), half.effects.single())
        // From no scale, the identity's: 1 × 1 about the centre.
        assertEquals(ArtScale(1.5, 1.5, ArtVector(2.0, 0.0)), half.scale)
    }

    @Test
    fun `given the spring back's undershoot, when blended below 0, then opacity, size and an arc stop at their ends`() {
        val from = leaf(opacity = 0.0, width = 1.0, shape = ArtShape.EllipseArc(0.0, 0.5))
        val to = leaf(opacity = 1.0, width = 5.0, shape = ArtShape.EllipseArc(0.5, 1.0))

        val under = ArtLerp.between(from, to, -0.5)

        assertEquals(0.0, under.opacity)
        val content = under.content as ArtContent.Shape
        assertEquals(0.0, content.size.width)
        assertEquals(ArtShape.EllipseArc(0.0, 0.25), content.shape)
    }

    @Test
    fun `given a cheering child, when blended halfway, then its shadow is halfway between 40 and 26 wide`() {
        val build = { cheering: Boolean ->
            ChildFigureArt.figure(
                ChildStage.KID,
                ChildGender.GIRL,
                AvatarSkin.MEDIUM,
                emptySet(),
                HeroPose.REST,
                cheering,
            )
        }

        val half = ArtLerp.between(build(false), build(true), 0.5)

        val shadow = half.children.first { it.part == "shadow" }.content as ArtContent.Shape
        assertEquals(33.0, shadow.size.width, 1e-9)
    }
}

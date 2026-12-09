package app.dadsaga.heroart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.dadsaga.heroart.art.ART_SYMBOLS
import app.dadsaga.heroart.art.ArtBounds
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtEffect
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.ArtTransform
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.artTextStyle
import app.dadsaga.heroart.art.dashIntervals
import app.dadsaga.heroart.art.degrees
import app.dadsaga.heroart.art.group
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.shape
import app.dadsaga.heroart.art.solid
import app.dadsaga.heroart.art.text
import app.dadsaga.heroart.art.toMatrix
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * What the Compose renderer computes before it draws (ADR-0093 §5): its matrix, the effects' layer bounds, the symbols
 * it knows, a dash's intervals, a text's style and the avatar's metrics.
 */
class ArtRendererTests {
    private val leaf = shape("leaf", ArtShape.Rectangle, 10.0, 4.0, solid(ink(HeroInk.INK)))

    @Test
    fun givenANodeScaledTurnedAndOffset_whenItsMatrixMapsAPoint_thenItLandsWhereArtTransformPutsIt() {
        val node =
            leaf.copy(
                scale = ArtScale(1.5, 0.5, ArtVector(1.0, 2.0)),
                rotation = degrees(30.0, x = -3.0, y = 4.0),
                offset = ArtVector(7.0, -2.0),
            )
        val point = ArtVector(2.5, -1.25)
        val expected = ArtTransform.of(node).apply(point)
        val mapped = ArtTransform.of(node).toMatrix().map(Offset(point.x.toFloat(), point.y.toFloat()))
        assertEquals(expected.x.toFloat(), mapped.x, EPSILON)
        assertEquals(expected.y.toFloat(), mapped.y, EPSILON)
    }

    @Test
    fun givenAFilledLeaf_whenBounded_thenItIsItsFrameAndAUnitOfSlack() {
        assertEquals(Rect(-6f, -3f, 6f, 3f), ArtBounds.of(leaf))
    }

    @Test
    fun givenAGroupWithATurnedAndOutlinedChild_whenBounded_thenTheChildsTurnedFrameAndOutlineAreIn() {
        val turned =
            leaf.copy(
                rotation = degrees(90.0),
                offset = ArtVector(20.0, 0.0),
                effects = listOf(ArtEffect.Outline(1.0, ink(HeroInk.INK))),
            )
        val bounds = ArtBounds.of(group("group", listOf(turned)))
        // The 12 × 6 slack frame turned a quarter is 6 × 12, then the outline's unit on each side.
        assertEquals(16f, bounds.left, EPSILON)
        assertEquals(-7f, bounds.top, EPSILON)
        assertEquals(24f, bounds.right, EPSILON)
        assertEquals(7f, bounds.bottom, EPSILON)
    }

    @Test
    fun givenAGlow_whenItsMarginIsTaken_thenItReachesFourAndAHalfRadii() {
        val effects = listOf(ArtEffect.Outline(0.7, ink(HeroInk.INK)), ArtEffect.Glow(ink(HeroInk.GOLD), 2.0))
        assertEquals(9.7f, ArtBounds.margin(effects), EPSILON)
    }

    @Test
    fun givenAnEmptyGroup_whenBounded_thenItIsEmpty() {
        assertEquals(Rect.Zero, ArtBounds.of(ArtNode("empty", ArtContent.Group(emptyList()))))
    }

    @Test
    fun givenEveryStyleAndChildCheeringOrNotWithEveryItem_whenItsSymbolsAreListed_thenTheRendererDrawsExactlyThose() {
        val children =
            ChildStage.entries.flatMap { stage ->
                ChildGender.entries.flatMap { gender ->
                    listOf(false, true).flatMap { isCheering ->
                        symbols(
                            ChildFigureArt.figure(
                                stage,
                                gender,
                                AvatarSkin.MEDIUM,
                                ChildTrait.entries.toSet(),
                                HeroPose.REST,
                                isCheering,
                            ),
                        ) +
                            symbols(
                                ChildFigureArt.figure(
                                    stage,
                                    gender,
                                    AvatarSkin.MEDIUM,
                                    emptySet(),
                                    HeroPose.REST,
                                    isCheering,
                                ),
                            )
                    }
                }
            }
        val names =
            children +
                HeroStyle.entries.flatMap { style ->
                    listOf(false, true).flatMap { isCheering ->
                        val figure =
                            HeroFigureArt.figure(
                                style,
                                AvatarSkin.MEDIUM,
                                HeroFeatures(glasses = HeroFeatures.Glasses.ROUND),
                                HeroEquipment(HeroItem.entries.toList(), medals = 4),
                                HeroPose.REST,
                                isCheering,
                            )
                        symbols(figure) + HeroItem.entries.flatMap { symbols(HeroItemArt.icon(it)) }
                    }
                }
        assertTrue(names.isNotEmpty())
        assertEquals(ART_SYMBOLS.keys, names.toSet())
    }

    @Test
    fun givenAnAvatar200High_whenItsGroundIsTaken_thenItIs11Over160OfIt() {
        assertEquals(13.75f, HeroAvatarDefaults.groundInset(200.dp).value, EPSILON)
        assertEquals(110.0 / 160.0, HeroAvatarDefaults.ASPECT_RATIO)
    }

    @Test
    fun givenAChild120High_whenItsGroundIsTaken_thenItIs6Over120OfIt() {
        assertEquals(6f, ChildAvatarDefaults.groundInset(120.dp).value, EPSILON)
        assertEquals(80.0 / 120.0, ChildAvatarDefaults.ASPECT_RATIO)
    }

    @Test
    fun givenADashedStroke_whenItsIntervalsAreTaken_thenTheyAreItsLengthsInDesignUnits() {
        assertArrayEquals(floatArrayOf(0.8f, 0.8f), ArtStroke(0.4, dash = listOf(0.8, 0.8)).dashIntervals())
        assertNull(ArtStroke(1.0).dashIntervals())
    }

    @Test
    fun givenALetterAt5Point5_whenStyledAt3PixelsAUnit_thenItIs16Point5PixelsOfBlackSans() {
        val style = artTextStyle(ArtContent.Text("A", 5.5, ink(HeroInk.HIGHLIGHT)), pixelsPerUnit = 3f)
        assertEquals(16.5f, style.fontSize.value, EPSILON)
        assertEquals(FontWeight.Black, style.fontWeight)
        assertEquals(FontFamily.Default, style.fontFamily)
    }

    @Test
    fun givenALetter_whenBounded_thenItsBoxHoldsAHeavyCapitalCentred() {
        val bounds = ArtBounds.of(text("letter", "A", 5.5, ink(HeroInk.HIGHLIGHT)))
        assertEquals(Offset.Zero, bounds.center)
        assertTrue(bounds.width >= 5.5f * 0.8f && bounds.height >= 5.5f * 1.2f, "$bounds")
    }

    private fun symbols(node: ArtNode): List<String> =
        listOfNotNull((node.content as? ArtContent.Symbol)?.name) + node.children.flatMap(::symbols)

    private companion object {
        const val EPSILON = 1e-4f
    }
}

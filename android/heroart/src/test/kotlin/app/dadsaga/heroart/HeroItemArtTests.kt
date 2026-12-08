package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtFill
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtVector
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The wardrobe's detailed icons (ADR-0108 §6) beside the worn items they add to. */
class HeroItemArtTests {
    @Test
    fun `given each item, when drawn as its icon, then it is the outlined art under the worn group`() {
        for (item in HeroItem.entries) {
            val icon = HeroItemArt.icon(item)
            assertEquals("worn", icon.part, "$item")
            assertTrue(icon.children.any { it.part == "art" && it.effects.isNotEmpty() }, "$item")
        }
    }

    @Test
    fun `given each item, when detailed, then it adds parts and changes none of the plain ones`() {
        for (item in HeroItem.entries) {
            val plain = HeroItemArt.item(item, detailed = false)
            val detailed = HeroItemArt.item(item, detailed = true)
            assertTrue(leaves(detailed).size > leaves(plain).size, "$item")
            assertEquals(plain, withoutPartsMissingFrom(detailed, plain), "$item")
        }
    }

    @Test
    fun `given each item detailed, when its dashes are listed, then only the burp cloths and the bags have them`() {
        val dashed =
            HeroItem.entries.filter { item -> leaves(HeroItemArt.icon(item)).any { dash(it).isNotEmpty() } }
        assertEquals(
            listOf(HeroItem.BURP_CLOTH, HeroItem.BURP_CLOTH_GOLD, HeroItem.DIAPER_BAG, HeroItem.MEGA_BAG),
            dashed,
        )
        assertEquals(listOf(1.0, 1.0), stitching(HeroItem.BURP_CLOTH))
        assertEquals(listOf(0.8, 0.8), stitching(HeroItem.DIAPER_BAG))
    }

    @Test
    fun `given each item detailed, when its text is listed, then only the blocks have letters, A, B and C`() {
        val texts = HeroItem.entries.associateWith { item -> leaves(HeroItemArt.icon(item)).mapNotNull(::text) }
        assertEquals(listOf("A", "B", "C"), texts.getValue(HeroItem.BLOCKS).map { it.text })
        assertTrue(texts.getValue(HeroItem.BLOCKS).all { it.pointSize == 5.5 })
        assertTrue(texts.filterKeys { it != HeroItem.BLOCKS }.values.all { it.isEmpty() })
    }

    @Test
    fun `given each item worn, when drawn, then it has no dash and no text`() {
        for (item in HeroItem.entries) {
            val worn = HeroItemArt.worn(item, glow = 1.0, outline = 0.7, sparkleAt = ArtVector(9.0, -9.0))
            assertTrue(leaves(worn).none { dash(it).isNotEmpty() || text(it) != null }, "$item")
        }
    }

    @Test
    fun `given a legendary item's icon, when drawn, then its glow and sparkle follow the tier glow, not the steam's`() {
        val icon = HeroItemArt.icon(HeroItem.THERMOS)
        val sparkle = icon.children.single { it.part == "sparkle" }
        assertEquals(0.75 + 0.35 * 0.6, sparkle.scale?.x)
        assertEquals(ArtVector(10.0, -10.0), sparkle.offset)
        // The steam at its fullest: 0.35 × glow 1.
        val puff =
            icon.children
                .single { it.part == "steam" }
                .children
                .first()
        val fill = ((puff.content as ArtContent.Shape).paint as ArtPaint.Fill).fill as ArtFill.Solid
        assertEquals(0.35, fill.color.opacity)
    }

    private fun stitching(item: HeroItem): List<Double> =
        leaves(HeroItemArt.icon(item)).map(::dash).single {
            it.isNotEmpty()
        }

    private fun leaves(node: ArtNode): List<ArtNode> =
        if (node.content is ArtContent.Group) node.children.flatMap(::leaves) else listOf(node)

    private fun dash(node: ArtNode): List<Double> =
        when (val paint = (node.content as? ArtContent.Shape)?.paint) {
            is ArtPaint.Stroke -> paint.stroke.dash
            is ArtPaint.StrokeBorder -> paint.stroke.dash
            else -> emptyList()
        }

    private fun text(node: ArtNode): ArtContent.Text? = node.content as? ArtContent.Text

    /** [detailed] with every child [plain] has no part of the same name dropped, group by group. */
    private fun withoutPartsMissingFrom(
        detailed: ArtNode,
        plain: ArtNode,
    ): ArtNode {
        val content = detailed.content as? ArtContent.Group ?: return detailed
        val plainChildren = plain.children.associateBy { it.part }
        val kept =
            content.children.mapNotNull { child ->
                plainChildren[child.part]?.let { withoutPartsMissingFrom(child, it) }
            }
        return detailed.copy(content = ArtContent.Group(kept))
    }
}

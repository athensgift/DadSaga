package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtLerp
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtTransform
import app.dadsaga.heroart.art.ArtVector
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The dad's description, as iOS's `HeroFigureArtTests` asks for it (ADR-0093 §7). */
class HeroFigureArtTests {
    private fun figure(
        style: HeroStyle,
        features: HeroFeatures = HeroFeatures.STANDARD,
        items: List<HeroItem> = emptyList(),
        medals: Int = 0,
        isCheering: Boolean = false,
        pose: HeroPose = HeroPose.REST,
    ): ArtNode =
        HeroFigureArt.figure(
            style = style,
            skin = AvatarSkin.MEDIUM_LIGHT,
            features = features,
            equipment = HeroEquipment(items, medals),
            pose = pose,
            isCheering = isCheering,
        )

    @Test
    fun `given Cool Dad who chose round glasses, when drawn, then his shades cover them and no frames are drawn`() {
        val head =
            figure(
                HeroStyle.COOL,
                HeroFeatures(glasses = HeroFeatures.Glasses.ROUND_UNDER_HEROS),
            ).node("body", "head")

        assertNotNull(head)
        assertNull(head?.child("glasses"))
    }

    @Test
    fun `given Smart Dad who chose no glasses, when drawn, then he wears his round frames`() {
        val features = HeroFeatures(glasses = HeroFeatures.Glasses.HEROS)
        val head = figure(HeroStyle.SMART, features).node("body", "head")

        assertNotNull(head?.child("glasses"))
    }

    @Test
    fun `given a shaved Super Dad, when drawn, then he has no quiff, and one with hair has`() {
        assertNull(figure(HeroStyle.HERO, HeroFeatures(hair = HeroFeatures.Hair.SHAVED)).node("body", "quiff"))
        assertNotNull(figure(HeroStyle.HERO, HeroFeatures(hair = HeroFeatures.Hair.SHORT)).node("body", "quiff"))
    }

    @Test
    fun `given two items for the shoulder, when drawn, then the last one is worn`() {
        val worn =
            figure(HeroStyle.SMART, items = listOf(HeroItem.BURP_CLOTH, HeroItem.BURP_CLOTH_GOLD))
                .node("body", "shoulderItem", "art")

        assertTrue(worn?.children.orEmpty().any { it.part.startsWith("fringe") }, worn.toString())
    }

    @Test
    fun `given every style, look, item and pose, when cheering instead of resting, then only numbers differ`() {
        val poses = listOf(HeroPose.REST, HeroPose.at(1.3))
        val looks =
            HeroFeatures.Beard.entries.flatMap { beard ->
                HeroFeatures.Glasses.entries.map { HeroFeatures(beard = beard, glasses = it) }
            }
        // One item at a time: the equipment wears one per slot, so a whole tier would hide most of them.
        val equipment = listOf(emptyList<HeroItem>()) + HeroItem.entries.map { listOf(it) }
        val cases =
            HeroStyle.entries.flatMap { style ->
                looks.flatMap { look -> equipment.flatMap { items -> poses.map { Triple(style, look, items) to it } } }
            }
        for ((case, pose) in cases) {
            val (style, look, items) = case
            val resting = figure(style, look, items, medals = 6, pose = pose)
            val cheering = figure(style, look, items, medals = 6, isCheering = true, pose = pose)
            assertTrue(ArtLerp.differsOnlyInNumbers(resting, cheering), "$style $look $items $pose")
        }
    }

    @Test
    fun `given six medals, when drawn, then four are on the chest`() {
        val medals = figure(HeroStyle.FIXER, medals = 6).node("body", "medals")

        assertEquals(listOf("medal.0", "medal.1", "medal.2", "medal.3"), medals?.children?.map { it.part })
    }

    @Test
    fun `given every style, look, item and pose, when described, then the nodes follow the renderer's rules`() {
        val poses = listOf(HeroPose.REST, HeroPose(bob = 2.5, eyeScale = 0.1, look = 1.2, sway = 4.0, glow = 1.0))
        val figures =
            HeroStyle.entries.flatMap { style ->
                HeroFeatures.Hair.entries.flatMap { hair ->
                    listOf(false, true).map { isCheering ->
                        // Each slot wears its last item: the legendary ones when cheering, the standard ones at rest.
                        val items = HeroItem.entries.filter { (it.tier == HeroItem.Tier.LEGENDARY) == isCheering }
                        "$style $hair cheering=$isCheering" to
                            figure(
                                style,
                                HeroFeatures(hair = hair, glasses = HeroFeatures.Glasses.ROUND),
                                items = items,
                                medals = 6,
                                isCheering = isCheering,
                                pose = poses[hair.ordinal % poses.size],
                            )
                    }
                }
            }
        for ((figure, tree) in figures) {
            for (node in tree.all()) {
                val name = "$figure › ${node.part}"
                // Sibling parts unique, so a renderer can key children by them.
                val parts = node.children.map { it.part }
                assertEquals(parts.toSet().size, parts.size, "$name: $parts")
                // Opacity and clip on leaves only.
                assertTrue(node.content !is ArtContent.Group || (node.opacity == 1.0 && node.clip == null), name)
                // Two effects at most, as iOS's ArtView applies.
                assertTrue(node.effects.size <= 2, name)
            }
        }
    }

    @Test
    fun `given a cheering Super Dad, when drawn, then his right hand is raised above his shoulder, beside his head`() {
        val cheering = figure(HeroStyle.HERO, isCheering = true)
        val arm = cheering.node("body", "arm.right")
        val hand = cheering.point("body", "arm.right", "hand")
        val shoulder = cheering.point("body", "arm.right", local = checkNotNull(arm?.rotation).pivot)
        val face = cheering.point("body", "head", "face")

        assertTrue(hand.y < shoulder.y - 20, "hand $hand, shoulder $shoulder")
        assertTrue(hand.x > face.x + 20, "hand $hand, face $face")
    }

    @Test
    fun `given a dad at rest, when drawn, then the inner mouth is there, transparent, so the cheer can fade it in`() {
        val path = arrayOf("body", "head", "beard", "mouth", "inner")

        assertEquals(0.0, figure(HeroStyle.CHEF).node(*path)?.opacity)
        assertEquals(1.0, figure(HeroStyle.CHEF, isCheering = true).node(*path)?.opacity)
    }
}

// Reading a description

internal fun ArtNode.child(part: String): ArtNode? = children.firstOrNull { it.part == part }

/** The node at a path of parts below this one. */
internal fun ArtNode.node(vararg path: String): ArtNode? =
    path.fold(this as ArtNode?) { node, part -> node?.child(part) }

/** This node and every node below it. */
internal fun ArtNode.all(): List<ArtNode> = listOf(this) + children.flatMap { it.all() }

/**
 * Where a node's centre is drawn, or a point given from its centre, in the coordinates of this node's centre: through
 * each node's [ArtTransform], up through its parents.
 */
internal fun ArtNode.point(
    vararg path: String,
    local: ArtVector = ArtVector.ZERO,
): ArtVector {
    val chain =
        path.runningFold(this) { node, part -> checkNotNull(node.child(part)) { "No $part in ${node.part}" } }.drop(1)
    return chain.reversed().fold(local) { point, node -> ArtTransform.of(node).apply(point) }
}

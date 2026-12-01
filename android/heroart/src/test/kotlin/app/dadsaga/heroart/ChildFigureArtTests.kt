package app.dadsaga.heroart

import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtLerp
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtVector
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/** The children's description, as iOS's `ChildFigureArtTests` asks for it (ADR-0094 §6). */
class ChildFigureArtTests {
    private fun child(
        stage: ChildStage,
        gender: ChildGender = ChildGender.BOY,
        traits: Set<ChildTrait> = emptySet(),
        pose: HeroPose = HeroPose.REST,
        isCheering: Boolean = false,
    ): ArtNode = ChildFigureArt.figure(stage, gender, AvatarSkin.MEDIUM, traits, pose, isCheering)

    @Test
    fun `given a baby who walks, when drawn mid-bob, then the baby stands and bobs on legs with shoes, as a toddler`() {
        val walking = child(ChildStage.BABY, traits = setOf(ChildTrait.WALKS), pose = HIGH)

        assertNotNull(walking.node("child", "legs", "shoe.left"))
        assertEquals(child(ChildStage.TODDLER, traits = setOf(ChildTrait.WALKS), pose = HIGH), walking)
        assertNotEquals(child(ChildStage.BABY, pose = HIGH).child("child")?.offset, walking.child("child")?.offset)
        assertNull(child(ChildStage.BABY).node("child", "legs", "shoe.left"))
    }

    @Test
    fun `given a baby, when drawn without a smile or a tooth, then only then the baby has a dummy`() {
        assertNotNull(child(ChildStage.BABY).node("child", "face", "dummy"))
        assertNull(child(ChildStage.BABY).node("child", "face", "mouth"))
        for (trait in listOf(ChildTrait.SMILE, ChildTrait.TOOTH)) {
            assertNull(child(ChildStage.BABY, traits = setOf(trait)).node("child", "face", "dummy"), "$trait")
            assertNotNull(child(ChildStage.BABY, traits = setOf(trait)).node("child", "face", "mouth"), "$trait")
        }
        assertNull(child(ChildStage.TODDLER).node("child", "face", "dummy"))
    }

    @Test
    fun `given a first tooth, when drawn, then it is drawn after the mouth, over it`() {
        val face = checkNotNull(child(ChildStage.KID, traits = setOf(ChildTrait.TOOTH)).node("child", "face"))

        assertEquals(listOf("mouth", "tooth"), face.children.takeLast(2).map { it.part })
    }

    @Test
    fun `given a cheering child of every stage, when drawn, then both hands are above their shoulders`() {
        for (stage in ChildStage.entries) {
            val cheering = child(stage, isCheering = true)
            for (arm in listOf("arm.left", "arm.right")) {
                val hand = cheering.point("child", arm, "hand")
                val pivot = checkNotNull(cheering.node("child", arm)?.rotation).pivot
                val shoulder = cheering.point("child", arm, local = pivot)
                assertTrue(hand.y < shoulder.y, "$stage $arm: hand $hand, shoulder $shoulder")
            }
        }
    }

    @Test
    fun `given every child, trait and pose, when cheering instead of resting, then only numbers differ`() {
        for (stage in ChildStage.entries) {
            for (gender in ChildGender.entries) {
                for (traits in listOf(emptySet(), ChildTrait.entries.toSet())) {
                    for (pose in listOf(HeroPose.REST, HIGH)) {
                        val resting = child(stage, gender, traits, pose, isCheering = false)
                        val cheering = child(stage, gender, traits, pose, isCheering = true)
                        assertTrue(ArtLerp.differsOnlyInNumbers(resting, cheering), "$stage $gender $traits $pose")
                    }
                }
            }
        }
    }

    @Test
    fun `given the party hat trait, when drawn, then the hat is there, and not without it`() {
        assertNotNull(child(ChildStage.PRESCHOOLER, traits = setOf(ChildTrait.PARTY_HAT)).node("child", "partyHat"))
        assertNull(child(ChildStage.PRESCHOOLER).node("child", "partyHat"))
    }

    @Test
    fun `given a standing child at rest, when drawn, then the shoes' soles are on the ground line`() {
        for (stage in listOf(ChildStage.TODDLER, ChildStage.PRESCHOOLER, ChildStage.KID)) {
            val figure = child(stage)
            val shoe = checkNotNull(figure.node("child", "legs", "shoe.left")?.content as? ArtContent.Shape)
            val sole = figure.point("child", "legs", "shoe.left", local = ArtVector(0.0, shoe.size.height / 2))
            // The ground line, through the shadow's centre; the soles sit in the shadow, a scaled 1.5 below it.
            val ground = ChildFigureArt.CANVAS.height / 2 - ChildFigureArt.GROUND_INSET
            assertTrue(abs(sole.y - ground) <= 1.5, "$stage: sole ${sole.y}, ground $ground")
        }
    }

    @Test
    fun `given every child, trait and pose, when described, then the nodes follow the renderer's rules`() {
        val figures =
            ChildStage.entries.flatMap { stage ->
                ChildGender.entries.flatMap { gender ->
                    listOf(emptySet(), ChildTrait.entries.toSet()).flatMap { traits ->
                        listOf(HeroPose.REST, HIGH).flatMap { pose ->
                            listOf(false, true).map { isCheering ->
                                "$stage $gender $traits $pose $isCheering" to
                                    child(stage, gender, traits, pose, isCheering)
                            }
                        }
                    }
                }
            }
        for ((name, tree) in figures) tree.all().forEach { checkRules(name, it) }
    }

    private fun checkRules(
        figure: String,
        node: ArtNode,
    ) {
        val name = "$figure › ${node.part}"
        val parts = node.children.map { it.part }
        assertEquals(parts.toSet().size, parts.size, "$name: $parts")
        assertTrue(node.content !is ArtContent.Group || (node.opacity == 1.0 && node.clip == null), name)
        assertTrue(node.effects.size <= 2, name)
        val shape = node.content as? ArtContent.Shape
        val arc = shape?.shape as? ArtShape.EllipseArc ?: return
        // An arc by angle and a trim along the outline agree on a circle, and on any ellipse at quarter turns.
        assertTrue(0 <= arc.start && arc.start < arc.end && arc.end <= 1, name)
        val quarters = listOf(arc.start, arc.end).all { (it * 4) % 1 == 0.0 }
        assertTrue(quarters || shape.size.width == shape.size.height, name)
    }

    private companion object {
        /** iOS's `HeroArtCases.high`. */
        val HIGH = HeroPose(bob = 2.5, breath = 1.02, eyeScale = 1.0, look = 1.2, sway = 4.0, glow = 1.0, pump = 1.0)
    }
}

package app.dadsaga.heroart

import app.dadsaga.heroart.ChildFeatures.Accessory
import app.dadsaga.heroart.ChildFeatures.Glasses
import app.dadsaga.heroart.ChildFeatures.Hair
import app.dadsaga.heroart.ChildFeatures.HairColor
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtVector
import app.dadsaga.heroart.art.ink
import app.dadsaga.heroart.art.solid
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * The look chosen for a child, as drawn (ADR-0131 §2, §7), as iOS's suite of the same name asks for it. What nothing
 * chosen draws is in the golden: the first ten children of `children.json`.
 */
class ChildLookDrawingTests {
    private fun child(
        stage: ChildStage,
        gender: ChildGender,
        features: ChildFeatures,
        traits: Set<ChildTrait> = emptySet(),
    ): ArtNode =
        checkNotNull(
            ChildFigureArt
                .figure(stage, gender, AvatarSkin.MEDIUM, traits, HIGH, isCheering = false, features)
                .child("child"),
        )

    /** What is worn in the hair, and the hair without it. */
    private class Look(
        val worn: List<ArtNode>,
        val hair: List<ArtNode>,
    )

    private fun look(child: ArtNode): Look {
        val (worn, onTop) = checkNotNull(child.child("hair")).children.partition { it.part in ACCESSORY_PARTS }
        return Look(worn, child.child("hairBehind")?.children.orEmpty() + onTop)
    }

    @Test
    fun `given a chosen hair, when drawn, then it is the same for both genders and keeps what each wears in it`() {
        for (stage in ChildStage.entries) {
            for (hair in Hair.entries) {
                val drawn = ChildGender.entries.associateWith { look(child(stage, it, ChildFeatures(hair))) }
                assertEquals(
                    1,
                    drawn.values
                        .map { it.hair }
                        .toSet()
                        .size,
                    "$stage $hair",
                )
                for ((gender, look) in drawn) {
                    val today = look(child(stage, gender, ChildFeatures.STANDARD))
                    assertEquals(today.worn, look.worn, "$stage $gender $hair")
                }
            }
        }
    }

    @Test
    fun `given hair and accessory both chosen, when drawn, then the whole child is the same for both genders`() {
        for (stage in ChildStage.entries) {
            for (hair in Hair.entries) {
                for (accessory in Accessory.entries) {
                    val look = ChildFeatures(hair, accessory = accessory)
                    assertEquals(
                        child(stage, ChildGender.BOY, look),
                        child(stage, ChildGender.GIRL, look),
                        "$stage $hair $accessory",
                    )
                }
            }
        }
    }

    @Test
    fun `given an accessory, when drawn on any hair, then it alone changes, and none takes it away`() {
        val parts =
            mapOf(
                Accessory.OFF to emptyList(),
                Accessory.BOW to listOf("bow"),
                Accessory.CLIP to listOf("clip", "clipEdge"),
                Accessory.HEADBAND to listOf("headband"),
            )
        assertEquals(Accessory.entries, parts.keys.toList())
        for (stage in ChildStage.entries) {
            for (gender in ChildGender.entries) {
                for (hair in listOf(null) + Hair.entries) {
                    val plain = look(child(stage, gender, ChildFeatures(hair)))
                    for ((accessory, expected) in parts) {
                        val look = look(child(stage, gender, ChildFeatures(hair, accessory = accessory)))
                        assertEquals(plain.hair, look.hair, "$stage $gender $hair $accessory")
                        assertEquals(expected, look.worn.map { it.part }, "$stage $gender $accessory")
                    }
                }
            }
        }
    }

    @Test
    fun `given nothing chosen, when drawn, then a girl's pigtails and ponytail show beside her head at every sway`() {
        val tails =
            mapOf(
                ChildStage.PRESCHOOLER to listOf("pigtail.left", "pigtail.right"),
                ChildStage.KID to listOf("tail"),
            )
        for (pose in listOf(HeroPose.REST, HIGH, LOW)) {
            for ((stage, parts) in tails) {
                val figure =
                    ChildFigureArt.figure(
                        stage,
                        ChildGender.GIRL,
                        AvatarSkin.MEDIUM,
                        emptySet(),
                        pose,
                        isCheering = false,
                    )
                val proportions = ChildFigureArt.Proportions.of(stage)
                for (part in parts) {
                    val tail = figure.node("child", "hairBehind", part)?.content as ArtContent.Shape
                    val end = ArtVector(0.0, tail.size.height / 2)
                    val tip = figure.point("child", "hairBehind", part, local = end)
                    assertTrue(abs(tip.x) > proportions.headRadius * proportions.scale, "$stage $part: ${tip.x}")
                }
            }
        }
    }

    @Test
    fun `given a hair colour, when drawn, then only the hair's paint changes`() {
        val tones =
            mapOf(
                HairColor.BLACK to HairTone.BLACK,
                HairColor.BROWN to HairTone.BROWN,
                HairColor.DARK_BLOND to HairTone.DARK_BLOND,
                HairColor.BLOND to HairTone.BLOND,
                HairColor.RED to HairTone.RED,
            )
        assertEquals(HairColor.entries, tones.keys.toList())
        for (stage in ChildStage.entries) {
            for (hair in listOf(null) + Hair.entries) {
                val natural = child(stage, ChildGender.GIRL, ChildFeatures(hair)).all()
                for ((color, tone) in tones) {
                    val dyed = child(stage, ChildGender.GIRL, ChildFeatures(hair, color)).all()
                    assertEquals(setOf(tone), dyed.mapNotNull { it.hairTone }.toSet(), "$stage $hair $color")
                    assertEquals(
                        natural.map { it.withoutHairTone() },
                        dyed.map { it.withoutHairTone() },
                        "$stage $hair $color",
                    )
                }
            }
        }
    }

    @Test
    fun `given a style a baby can't wear, when drawn, then it is short, also once he walks`() {
        for (traits in listOf(emptySet(), setOf(ChildTrait.WALKS))) {
            fun baby(hair: Hair) = child(ChildStage.BABY, ChildGender.BOY, ChildFeatures(hair), traits)

            for (hair in Hair.entries) {
                val isShort = hair !in listOf(Hair.LITTLE, Hair.CURLY)
                assertEquals(isShort, baby(hair) == baby(Hair.SHORT), "$hair $traits")
            }
        }
    }

    @Test
    fun `given glasses, when drawn at each age, then a rim is centred over each eye, and nothing else changes`() {
        for (stage in ChildStage.entries) {
            val bare = checkNotNull(child(stage, ChildGender.BOY, ChildFeatures.STANDARD).child("face"))
            assertNull(bare.child("glasses"))
            for (glasses in Glasses.entries) {
                val face = checkNotNull(child(stage, ChildGender.BOY, ChildFeatures(glasses = glasses)).child("face"))
                assertEquals(bare.children, face.children.dropLast(1), "$stage $glasses")
                val worn = face.children.last()
                assertEquals("glasses", worn.part)
                for (side in listOf("left", "right")) {
                    assertEquals(face.child("eye.$side")?.offset, worn.child("rim.$side")?.offset, "$stage $glasses")
                }
            }
        }
    }

    @Test
    fun `given a party hat, when drawn, then it sits in its place over every hair and accessory`() {
        val hat = setOf(ChildTrait.PARTY_HAT)
        for (stage in ChildStage.entries) {
            val today = child(stage, ChildGender.BOY, ChildFeatures.STANDARD, hat).child("partyHat")
            for (hair in Hair.entries) {
                for (accessory in Accessory.entries) {
                    val drawn = child(stage, ChildGender.BOY, ChildFeatures(hair, accessory = accessory), hat)
                    assertEquals(today, drawn.child("partyHat"))
                    val parts = drawn.children.map { it.part }
                    assertTrue(parts.indexOf("partyHat") > parts.indexOf("hair"), "$stage $hair $accessory")
                }
            }
        }
    }

    @Test
    fun `given every look, when described, then sibling parts are unique`() {
        for (stage in ChildStage.entries) {
            for (hair in Hair.entries) {
                for (accessory in listOf(null) + Accessory.entries) {
                    val look = ChildFeatures(hair, accessory = accessory, glasses = Glasses.ROUND)
                    for (node in child(stage, ChildGender.GIRL, look).all()) {
                        val parts = node.children.map { it.part }
                        assertEquals(parts.toSet().size, parts.size, "$stage $hair: $parts")
                    }
                }
            }
        }
    }

    /** The node alone, without its children, its hair in one fixed tone: what a hair colour must leave as it is. */
    private fun ArtNode.withoutHairTone(): ArtNode {
        val content = content
        return when {
            content is ArtContent.Group -> {
                copy(content = ArtContent.Group(emptyList()))
            }

            content is ArtContent.Shape && hairTone != null -> {
                copy(
                    content = content.copy(paint = plain(content.paint)),
                )
            }

            else -> {
                this
            }
        }
    }

    private fun plain(paint: ArtPaint): ArtPaint =
        when (paint) {
            is ArtPaint.Fill -> solid(ink(HeroInk.INK))
            is ArtPaint.Stroke -> paint.copy(color = ink(HeroInk.INK))
            is ArtPaint.StrokeBorder -> paint.copy(color = ink(HeroInk.INK))
        }

    private companion object {
        val ACCESSORY_PARTS = setOf("bow", "clip", "clipEdge", "clip.left", "clip.right", "band", "headband")
        val HIGH = HeroPose(bob = 2.5, breath = 1.02, eyeScale = 1.0, look = 1.2, sway = 4.0, glow = 1.0, pump = 1.0)
        val LOW =
            HeroPose(
                bob = -1.7,
                breath = 0.987,
                eyeScale = 0.1,
                look = -0.9,
                sway = -3.3,
                glow = 0.15,
                pump = 0.35,
            )
    }
}

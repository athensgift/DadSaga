package app.dadsaga.heroart

import app.dadsaga.heroart.HeroFeatures.Beard
import app.dadsaga.heroart.HeroFeatures.Glasses
import app.dadsaga.heroart.HeroFeatures.Hair
import app.dadsaga.heroart.HeroFeatures.HairColor
import app.dadsaga.heroart.art.ArtNode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The dad's looks of ADR-0131 §1 and §7, as rules over every combination, as iOS's suite of the same name asks for
 * them; the goldens pin some of them to the shape.
 */
class DadLookDrawingTests {
    private fun body(
        style: HeroStyle,
        features: HeroFeatures,
    ): ArtNode =
        checkNotNull(
            HeroFigureArt
                .figure(
                    style = style,
                    skin = AvatarSkin.MEDIUM,
                    features = features,
                    equipment = HeroEquipment(),
                    pose = HeroPose.REST,
                    isCheering = false,
                ).child("body"),
        )

    private fun beard(
        beard: Beard,
        color: HairColor = HairColor.BROWN,
        isCheering: Boolean = false,
    ): ArtNode = HeroFigureArt.beard(HeroFeatures(hairColor = color, beard = beard), isCheering)

    /** The leaves of the hair in front of the head and behind it, placed from the head's centre. */
    private fun hairLeaves(body: ArtNode): List<ArtNode> =
        body.child("head")?.children.orEmpty().flatMap { part ->
            when {
                part.part == "hair" || part.part == "hair.edge" -> part.children
                BEHIND.any { part.part.startsWith(it) } -> listOf(part)
                else -> emptyList()
            }
        }

    // Glasses

    @Test
    fun `given each hero and choice of glasses, when worn, then the choice wins, and the first two draw as in 1_0`() {
        for (style in HeroStyle.entries) {
            assertEquals(WornGlasses.NONE, style.wornGlasses(Glasses.OFF))
            assertEquals(WornGlasses.ROUND, style.wornGlasses(Glasses.ROUND))
            assertEquals(WornGlasses.SQUARE, style.wornGlasses(Glasses.SQUARE))
            assertEquals(
                if (style == HeroStyle.COOL) WornGlasses.SHADES else WornGlasses.ROUND,
                style.wornGlasses(Glasses.ROUND_UNDER_HEROS),
            )
            val own =
                when (style) {
                    HeroStyle.COOL -> WornGlasses.SHADES
                    HeroStyle.SMART -> WornGlasses.ROUND
                    HeroStyle.HERO, HeroStyle.STRONG, HeroStyle.CHEF, HeroStyle.FIXER -> WornGlasses.NONE
                }
            assertEquals(own, style.wornGlasses(Glasses.HEROS))
            assertEquals(style == HeroStyle.COOL || style == HeroStyle.SMART, style.hasOwnGlasses)
        }
    }

    @Test
    fun `given Cool Dad without his shades, when drawn, then he keeps his cap`() {
        for (glasses in listOf(Glasses.OFF, Glasses.ROUND, Glasses.SQUARE)) {
            val body = body(HeroStyle.COOL, HeroFeatures(glasses = glasses))
            assertEquals(listOf("dome", "brim", "button"), body.child("cap")?.children?.map { it.part })
            assertEquals(glasses != Glasses.OFF, body.node("head", "glasses") != null)
        }
    }

    // Hair and hats

    @Test
    fun `given each hat, when drawn, then the edge the hair reads is the one drawn`() {
        val edges =
            mapOf(
                HeroStyle.COOL to arrayOf("cap", "brim"),
                HeroStyle.CHEF to arrayOf("toque", "band"),
                HeroStyle.FIXER to arrayOf("hardHat", "brim"),
            )
        for (style in HeroStyle.entries) {
            val path = edges[style]
            if (path == null) {
                assertNull(style.hatEdge, "$style")
            } else {
                val drawn = checkNotNull(body(style, HeroFeatures()).node(*path)?.bottom)
                assertEquals(drawn, checkNotNull(style.hatEdge), TOLERANCE, "$style")
            }
        }
    }

    @Test
    fun `given a hat and a new hair style, when drawn, then no hair rises above the hat's lower edge`() {
        for (style in HeroStyle.entries) {
            val edge = style.hatEdge ?: continue
            for (hair in listOf(Hair.THINNING, Hair.AFRO, Hair.BRAIDS, Hair.BUN, Hair.PONYTAIL)) {
                for (color in HairColor.entries) {
                    val leaves = hairLeaves(body(style, HeroFeatures(hair, color)))
                    assertTrue(leaves.isNotEmpty(), "$style $hair")
                    for (leaf in leaves) {
                        val top = checkNotNull(leaf.top)
                        assertTrue(top >= edge - TOLERANCE, "$style $hair $color › ${leaf.part}: $top")
                    }
                }
            }
        }
    }

    @Test
    fun `given a hat over a bun or a ponytail, when drawn, then hair joins it to the head`() {
        for (style in HeroStyle.entries) {
            val edge = style.hatEdge ?: continue
            for ((hair, tied) in listOf(Hair.BUN to "bun", Hair.PONYTAIL to "tail")) {
                for (color in HairColor.entries) {
                    val look = "$style $hair $color"
                    val leaves = hairLeaves(body(style, HeroFeatures(hair, color)))
                    val swept = checkNotNull(leaves.firstOrNull { it.part == "swept" }) { look }
                    val tail = checkNotNull(leaves.firstOrNull { it.part == tied }) { look }
                    // No more than the width of white hair's line below the hat.
                    assertTrue(checkNotNull(swept.top) <= edge + 0.8 + TOLERANCE, look)
                    // An ear ends 24 from the middle.
                    assertTrue(swept.outline.any { it.x > 24 }, look)
                    assertTrue(swept.outline.any { hypot(it.x, it.y + 24) < 20 }, look)
                    val halfWidth = swept.outline.maxOf { it.x } - swept.offset.x
                    val halfHeight = swept.outline.maxOf { it.y } - swept.offset.y
                    assertTrue(
                        tail.outline.any {
                            hypot((it.x - swept.offset.x) / halfWidth, (it.y - swept.offset.y) / halfHeight) < 1
                        },
                        look,
                    )
                }
            }
        }
    }

    /** Curly hair is left out: its drawing is 1.0's, frozen, and the eyes are drawn over its lowest curls. */
    @Test
    fun `given each hair but curly, when drawn on each hero, then none of it lies over the eyes`() {
        for (style in HeroStyle.entries) {
            for (hair in Hair.entries - Hair.CURLY) {
                for (color in KINDS_OF_COLOR) {
                    val body = body(style, HeroFeatures(hair, color))
                    // Behind the head the face covers it.
                    val leaves =
                        listOfNotNull(body.node("head", "hair"), body.child("turban")).flatMap { it.children }
                    for (leaf in leaves) {
                        // The white of an eye is 9 × 10, centred at (±8, -28).
                        val over = leaf.outline.filter { hypot((abs(it.x) - 8) / 4.5, (it.y + 28) / 5) < 1 }
                        assertTrue(over.isEmpty(), "$style $hair $color › ${leaf.part}")
                    }
                }
            }
        }
    }

    @Test
    fun `given braids, when drawn, then each crossing lies on its braid`() {
        for (style in HeroStyle.entries) {
            val leaves = hairLeaves(body(style, HeroFeatures(Hair.BRAIDS)))
            for (side in listOf("left.back", "left.front", "right.back", "right.front")) {
                val bottom = checkNotNull(leaves.first { it.part == "braid.$side" }.bottom)
                val crossings = leaves.filter { it.part.startsWith("crossing.$side.") }
                assertTrue(crossings.size >= 4, "$style $side")
                for (crossing in crossings) {
                    // Clear of the rounded tip, 2.9 high.
                    assertTrue(checkNotNull(crossing.bottom) <= bottom - 1.5, "$style ${crossing.part}")
                }
            }
        }
    }

    @Test
    fun `given a side parting under a hat, when drawn, then it is short hair`() {
        fun onTop(hair: Hair) = HeroFigureArt.hairOnTop(HeroFeatures(hair), AvatarSkin.MEDIUM, hatEdge = -38.0)

        assertEquals(onTop(Hair.SHORT), onTop(Hair.SIDE_PART))
    }

    @Test
    fun `given a turban, when drawn, then it takes the hat's or the band's place and leaves the shades and the bulb`() {
        for (style in HeroStyle.entries) {
            val body = body(style, HeroFeatures(Hair.TURBAN))
            assertNotNull(body.child("turban"), "$style")
            for (part in listOf("toque", "hardHat", "headband", "quiff")) assertNull(body.child(part), "$style $part")
            assertNull(body.node("cap", "dome"), "$style")
            assertNull(body.node("head", "hair"), "$style")
        }
        assertNotNull(body(HeroStyle.COOL, HeroFeatures(Hair.TURBAN)).node("cap", "lens.left"))
        assertNull(body(HeroStyle.COOL, HeroFeatures(Hair.TURBAN, glasses = Glasses.OFF)).child("cap"))
        assertNotNull(body(HeroStyle.SMART, HeroFeatures(Hair.TURBAN)).child("bulb"))
    }

    @Test
    fun `given free hair or a turban, when drawn, then it stays clear of Smart Dad's bulb`() {
        for (hair in Hair.entries) {
            // White's edge reaches a little higher.
            for (color in listOf(HairColor.BROWN, HairColor.WHITE)) {
                val body = body(HeroStyle.SMART, HeroFeatures(hair, color))
                val tops = (hairLeaves(body) + body.child("turban")?.children.orEmpty()).mapNotNull { it.top }
                val bulb = checkNotNull(body.child("bulb"))
                // The bulb is drawn 8 down from its centre.
                assertTrue(tops.min() >= bulb.offset.y + 8, "$hair $color")
            }
        }
    }

    @Test
    fun `given each hair, when Super Dad is drawn, then short, curly and long alone have his quiff`() {
        for (hair in Hair.entries) {
            val hasQuiff = body(HeroStyle.HERO, HeroFeatures(hair)).child("quiff") != null
            assertEquals(hair in listOf(Hair.SHORT, Hair.CURLY, Hair.LONG), hasQuiff, "$hair")
        }
    }

    // Beard and tones

    @Test
    fun `given each beard, when drawn, then the smile is outlined where the lip is bare, and in a white beard`() {
        for (beard in Beard.entries) {
            for (color in HairColor.entries) {
                val isOnBeard = beard in listOf(Beard.SHORT, Beard.FULL, Beard.LONG)
                val outline = beard(beard, color).node("mouth", "outline")
                assertEquals(!isOnBeard || color == HairColor.WHITE, outline != null, "$beard $color")
            }
        }
    }

    @Test
    fun `given a long beard of each colour, when drawn, then it ends above the crest's letter`() {
        // The letter is 8 high, with a stroke 2.2 wide around it.
        val letter = body(HeroStyle.HERO, HeroFeatures()).point("torso", "outfit", "crest", "letter").y - 5.1
        for (color in HairColor.entries) {
            val bottom = beard(Beard.LONG, color).children.mapNotNull { it.bottom }.max()
            assertTrue(bottom <= letter, "$color: beard $bottom, letter $letter")
        }
    }

    @Test
    fun `given a goatee of each colour, when drawn, then it stays on the chin`() {
        for (color in HairColor.entries) {
            val chin = beard(Beard.GOATEE, color).children.filter { it.part.startsWith("chin") }.flatMap { it.outline }
            assertTrue(chin.isNotEmpty())
            // The face is 40 wide, centred at y -24.
            assertTrue(chin.all { hypot(it.x, it.y + 24) <= 20 + TOLERANCE }, "$color")
        }
    }

    @Test
    fun `given stubble, when drawn, then its dots are on the face and clear of the mouth`() {
        for (isCheering in listOf(false, true)) {
            val beard = beard(Beard.STUBBLE, isCheering = isCheering)
            val dots = beard.children.filter { it.part.startsWith("stubble.dot") }.flatMap { it.outline }
            assertTrue(dots.isNotEmpty())
            // The face is 40 wide, centred at y -24.
            assertTrue(dots.all { hypot(it.x, it.y + 24) <= 20 })
            val mouth = checkNotNull(beard.child("mouth"))
            val outline = mouth.all().flatMap { it.outline }
            val width = outline.maxOf { it.x }
            val bottom = mouth.offset.y + outline.maxOf { it.y }
            assertTrue(dots.all { abs(it.x) >= width || it.y >= bottom })
        }
    }

    @Test
    fun `given each hair colour, when the dad is drawn, then each part has the tone §7 gives it`() {
        assertEquals(HairColor.entries, PAINTED.keys.toList())
        for ((color, tones) in PAINTED) {
            val head = checkNotNull(body(HeroStyle.HERO, HeroFeatures(hairColor = color)).child("head"))
            assertEquals(tones[0], head.node("hair", "dome")?.hairTone, "$color")
            assertEquals(tones[1], head.node("hair", "sideburn.left")?.hairTone, "$color")
            assertEquals(tones[2], head.child("brow.left")?.hairTone, "$color")
            for (beard in listOf(Beard.SHORT, Beard.FULL, Beard.MOUSTACHE, Beard.GOATEE, Beard.LONG)) {
                val hairs = beard(beard, color).children.filter { it.part in BEARD_PARTS }
                assertTrue(hairs.isNotEmpty() && hairs.all { it.hairTone == tones[3] }, "$color $beard")
            }
            val shaved =
                HeroFigureArt.hairOnTop(HeroFeatures(Hair.SHAVED, color), AvatarSkin.MEDIUM, hatEdge = null)
            assertEquals(tones[4], shaved?.child("shadow")?.hairTone, "$color")
            assertEquals(tones[4], beard(Beard.STUBBLE, color).child("stubble")?.hairTone, "$color")
        }
    }

    @Test
    fun `given each hair colour, when drawn, then only salt and pepper has strands and only white has an edge`() {
        for (hair in Hair.entries - BARE) {
            for (color in HairColor.entries) {
                val body = body(HeroStyle.HERO, HeroFeatures(hair, color))
                val leaves = hairLeaves(body) + body.node("head", "beard")?.children.orEmpty()
                val edges = leaves.filter { it.part.endsWith(".edge") }
                assertEquals(color != HairColor.WHITE, edges.isEmpty(), "$hair $color")
                assertTrue(edges.all { it.hairTone == HairTone.GREY }, "$hair $color")
                val strands = leaves.filter { it.part.startsWith("beard.strand") }
                assertEquals(color != HairColor.SALT_AND_PEPPER, strands.isEmpty(), "$hair $color")
            }
        }
    }

    @Test
    fun `given white hair, when drawn, then its edge is behind the face and no line crosses the face or the hair`() {
        for (style in HeroStyle.entries) {
            for (hair in Hair.entries - BARE) {
                val name = "$style $hair"
                val body = body(style, HeroFeatures(hair, HairColor.WHITE))
                val head = checkNotNull(body.child("head")).children
                val face = head.indexOfFirst { it.part == "face" }
                val inFront = head.drop(face).filter { it.part == "hair" }.flatMap { it.children }
                assertTrue(inFront.none { it.part.endsWith(".edge") }, name)
                assertTrue(head.take(face).any { it.part.endsWith(".edge") }, name)
                // The patch at the temples covers every line behind it.
                val patch = head.indexOfFirst { it.part == "hair.under" }
                if (patch >= 0) assertTrue(head.subList(patch, face).none { it.part.endsWith(".edge") }, name)
                val parts = body.children.map { it.part }
                assertEquals("quiff" in parts, "quiff.edge" in parts, name)
                assertTrue(parts.indexOf("quiff.edge") < parts.indexOf("head"), name)
            }
        }
    }

    @Test
    fun `given every hair, colour, beard and pair of glasses, when described, then sibling parts are unique`() {
        val looks =
            Hair.entries.flatMap { hair ->
                Beard.entries.flatMap { beard ->
                    KINDS_OF_COLOR.map { HeroFeatures(hair, it, beard, Glasses.SQUARE) }
                }
            }
        for (style in HeroStyle.entries) {
            for (look in looks) {
                for (node in body(style, look).all()) {
                    val parts = node.children.map { it.part }
                    assertEquals(parts.toSet().size, parts.size, "$style $look: $parts")
                }
            }
        }
    }

    private companion object {
        const val TOLERANCE = 0.001

        val BEHIND = listOf("hair.back", "hair.under", "afro", "braid", "crossing", "bun", "tail", "swept")

        /** One tone, a mix of two, and one with an edge. */
        val KINDS_OF_COLOR = listOf(HairColor.BROWN, HairColor.SALT_AND_PEPPER, HairColor.WHITE)

        /** No hair of their own to edge. */
        val BARE = setOf(Hair.SHAVED, Hair.TURBAN)

        val BEARD_PARTS = setOf("jaw", "moustache", "moustache.left", "chin", "length", "tip")

        /**
         * The tones of hair, brows and beard as §7 gives them: the hair on top, the temples, the brows, the beard, and
         * the shadow of a shaved head or of stubble.
         */
        val PAINTED =
            mapOf(
                HairColor.BLACK to List(5) { HairTone.BLACK },
                HairColor.BROWN to List(5) { HairTone.BROWN },
                HairColor.DARK_BLOND to List(5) { HairTone.DARK_BLOND },
                HairColor.BLOND to List(5) { HairTone.BLOND },
                HairColor.RED to List(5) { HairTone.RED },
                HairColor.GREY to List(5) { HairTone.GREY },
                HairColor.SALT_AND_PEPPER to
                    listOf(HairTone.BLACK, HairTone.GREY, HairTone.BLACK, HairTone.GREY, HairTone.GREY),
                HairColor.WHITE to
                    listOf(HairTone.WHITE, HairTone.WHITE, HairTone.GREY, HairTone.WHITE, HairTone.GREY),
            )
    }
}

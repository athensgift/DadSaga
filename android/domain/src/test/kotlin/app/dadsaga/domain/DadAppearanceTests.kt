package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

/** The Swift suite `DadAppearance`: the standard look and the rules "Your hero" uses (ADR-0044, ADR-0108 §5). */
class DadAppearanceTests {
    @ParameterizedTest
    @MethodSource("tonesAndHair")
    fun `given each skin tone, when nothing is chosen, then short hair, a full beard and the tone's hair colour`(
        tone: SkinTone,
        hairColor: DadAppearance.HairColor,
    ) {
        assertEquals(
            DadAppearance(
                hair = DadAppearance.Hair.SHORT,
                hairColor = hairColor,
                beard = DadAppearance.Beard.FULL,
                glasses = DadAppearance.Glasses.HEROS,
            ),
            DadAppearance.standard(tone),
        )
    }

    @Test
    fun `given a look, when choosing no beard, then only the beard changes`() {
        val look =
            DadAppearance(
                hair = DadAppearance.Hair.CURLY,
                hairColor = DadAppearance.HairColor.RED,
                beard = DadAppearance.Beard.FULL,
                glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
            )

        assertEquals(look.copy(beard = DadAppearance.Beard.NONE), look.choosing("none", DadAppearance.Part.BEARD))
        assertEquals(look, look.choosing("round", DadAppearance.Part.GLASSES))
    }

    @Test
    fun `given the tone's own hair colour, when the tone changes, then the hair follows, and a chosen colour stays`() {
        val standard = DadAppearance.standard(SkinTone.LIGHT)
        assertEquals(
            DadAppearance.HairColor.BLACK,
            standard.changingSkinTone(SkinTone.LIGHT, SkinTone.DARK).hairColor,
        )

        val red = DadAppearance(hairColor = DadAppearance.HairColor.RED)
        assertEquals(red, red.changingSkinTone(SkinTone.LIGHT, SkinTone.DARK))
    }

    @Test
    fun `given an option a part doesn't have, when choosing it, then there is no look`() {
        assertNull(DadAppearance().choosing("goatee", DadAppearance.Part.BEARD))
        assertNull(DadAppearance().choosing("curly", DadAppearance.Part.BEARD))
    }

    /** What 1.0 stored for each option is what it still means: no saga is rewritten (ADR-0131 §1). */
    @Test
    fun `given the glasses, when stored, then 1-0's two strings are the hero's own and the round pair under them`() {
        assertEquals(
            listOf("none", "round", "off", "roundFrames", "square"),
            DadAppearance.Glasses.entries.map { it.rawValue },
        )
        assertEquals("none", DadAppearance.Glasses.HEROS.rawValue)
        assertEquals("round", DadAppearance.Glasses.ROUND_UNDER_HEROS.rawValue)
        assertEquals(DadAppearance.Glasses.HEROS, DadAppearance().glasses)
    }

    /** Kotlin only: Swift's enums are these words by their case names; here each is written out. */
    @Test
    fun `given the hair, its colours and the beards, when stored, then each is the Swift core's string`() {
        assertEquals(
            listOf(
                "short",
                "curly",
                "long",
                "shaved",
                "thinning",
                "afro",
                "braids",
                "bun",
                "ponytail",
                "sidePart",
                "turban",
            ),
            DadAppearance.Hair.entries.map { it.rawValue },
        )
        assertEquals(
            listOf("black", "brown", "darkBlond", "blond", "red", "grey", "saltAndPepper", "white"),
            DadAppearance.HairColor.entries.map { it.rawValue },
        )
        assertEquals(
            listOf("none", "short", "full", "moustache", "goatee", "stubble", "long"),
            DadAppearance.Beard.entries.map { it.rawValue },
        )
    }

    /** The names come with the content (ADR-0131 §9): until then the menus offer what 1.0 did, and choose the same. */
    @Test
    fun `given the new looks, when listing the options, then 1-0's alone are offered, and only those can be chosen`() {
        assertEquals(listOf("short", "curly", "long", "shaved"), DadAppearance.optionIDs(DadAppearance.Part.HAIR))
        assertEquals(
            listOf("black", "brown", "blond", "red", "grey"),
            DadAppearance.optionIDs(DadAppearance.Part.HAIR_COLOR),
        )
        assertEquals(listOf("none", "short", "full"), DadAppearance.optionIDs(DadAppearance.Part.BEARD))
        assertEquals(listOf("none", "round"), DadAppearance.optionIDs(DadAppearance.Part.GLASSES))
        assertEquals(
            DadAppearance.Glasses.HEROS,
            DadAppearance(glasses = DadAppearance.Glasses.SQUARE)
                .choosing("none", DadAppearance.Part.GLASSES)
                ?.glasses,
        )
        assertEquals(
            DadAppearance.Glasses.ROUND_UNDER_HEROS,
            DadAppearance().choosing("round", DadAppearance.Part.GLASSES)?.glasses,
        )
        assertNull(DadAppearance().choosing("turban", DadAppearance.Part.HAIR))
        assertNull(DadAppearance().choosing("white", DadAppearance.Part.HAIR_COLOR))
        assertNull(DadAppearance().choosing("off", DadAppearance.Part.GLASSES))
        assertNull(DadAppearance().choosing("square", DadAppearance.Part.GLASSES))
    }

    @Test
    fun `given each part, when listing its options, then the chosen one is always among them`() {
        val look =
            DadAppearance(
                hair = DadAppearance.Hair.LONG,
                hairColor = DadAppearance.HairColor.GREY,
                beard = DadAppearance.Beard.SHORT,
                glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
            )
        for (part in DadAppearance.Part.entries) {
            assertTrue(DadAppearance.optionIDs(part).contains(look.optionID(part)), part.rawValue)
        }
    }

    @Test
    fun `given a profile made with only a dark skin tone, when reading its look, then it is dark's standard one`() {
        val profile =
            PlayerProfile(id = testDad, children = emptyList(), heroClassID = "h1", dadSkinTone = SkinTone.DARK)

        assertEquals(DadAppearance.standard(SkinTone.DARK), profile.dadAppearance)
    }

    companion object {
        @JvmStatic
        fun tonesAndHair(): List<Arguments> =
            listOf(
                Arguments.of(SkinTone.LIGHT, DadAppearance.HairColor.BROWN),
                Arguments.of(SkinTone.MEDIUM_LIGHT, DadAppearance.HairColor.BROWN),
                Arguments.of(SkinTone.MEDIUM, DadAppearance.HairColor.BROWN),
                Arguments.of(SkinTone.MEDIUM_DARK, DadAppearance.HairColor.BLACK),
                Arguments.of(SkinTone.DARK, DadAppearance.HairColor.BLACK),
            )
    }
}

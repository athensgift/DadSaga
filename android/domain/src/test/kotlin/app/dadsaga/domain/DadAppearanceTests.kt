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
                glasses = DadAppearance.Glasses.NONE,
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
                glasses = DadAppearance.Glasses.ROUND,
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

    @Test
    fun `given each part, when listing its options, then the chosen one is always among them`() {
        val look =
            DadAppearance(
                hair = DadAppearance.Hair.LONG,
                hairColor = DadAppearance.HairColor.GREY,
                beard = DadAppearance.Beard.SHORT,
                glasses = DadAppearance.Glasses.ROUND,
            )
        for (part in DadAppearance.Part.entries) {
            assertTrue(DadAppearance.optionIDs(part).contains(look.optionID(part)), part.rawValue)
        }
        assertEquals(listOf("none", "short", "full"), DadAppearance.optionIDs(DadAppearance.Part.BEARD))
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

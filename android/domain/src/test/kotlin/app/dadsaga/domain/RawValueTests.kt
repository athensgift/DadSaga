package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Android's own: the words the content and the contract use, and their order, both the Swift core's. */
class RawValueTests {
    @Test
    fun `given the skills, when listing them, then they are the four words in the Swift core's order`() {
        assertEquals(listOf("care", "play", "patience", "resilience"), Skill.entries.map { it.rawValue })
    }

    @Test
    fun `given the audiences, when listing them, then they are the three words in the Swift core's order`() {
        assertEquals(listOf("partner", "olderSibling", "youngerSibling"), Audience.entries.map { it.rawValue })
    }

    @Test
    fun `given a word in another case or with a space, when reading it, then it is no skill, audience or part`() {
        assertEquals(Skill.CARE, Skill.of("care"))
        assertNull(Skill.of("Care"))
        assertNull(Skill.of("CARE"))
        assertNull(Skill.of("care "))
        assertEquals(Audience.OLDER_SIBLING, Audience.of("olderSibling"))
        assertNull(Audience.of("Partner"))
        assertNull(Audience.of("OLDER_SIBLING"))
        assertEquals(DadAppearance.Part.HAIR_COLOR, DadAppearance.Part.of("hairColor"))
        assertNull(DadAppearance.Part.of("haircolor"))
    }

    @Test
    fun `given the look's parts, when listing each one's options, then they are the Swift core's, in its order`() {
        assertEquals(
            listOf("hair", "hairColor", "beard", "glasses"),
            DadAppearance.Part.entries.map { it.rawValue },
        )
        assertEquals(listOf("short", "curly", "long", "shaved"), DadAppearance.optionIDs(DadAppearance.Part.HAIR))
        assertEquals(
            listOf("black", "brown", "blond", "red", "grey"),
            DadAppearance.optionIDs(DadAppearance.Part.HAIR_COLOR),
        )
        assertEquals(listOf("none", "short", "full"), DadAppearance.optionIDs(DadAppearance.Part.BEARD))
        assertEquals(listOf("none", "round"), DadAppearance.optionIDs(DadAppearance.Part.GLASSES))
    }

    @Test
    fun `given no choice, when making a look, then it is short brown hair, a full beard and no glasses`() {
        assertEquals(
            DadAppearance(
                DadAppearance.Hair.SHORT,
                DadAppearance.HairColor.BROWN,
                DadAppearance.Beard.FULL,
                DadAppearance.Glasses.HEROS,
            ),
            DadAppearance(),
        )
    }

    @Test
    fun `given genders and skin tones, when listing them, then they are the Swift core's words, in its order`() {
        assertEquals(listOf("boy", "girl"), Gender.entries.map { it.rawValue })
        assertEquals(
            listOf("light", "mediumLight", "medium", "mediumDark", "dark"),
            SkinTone.entries.map { it.rawValue },
        )
    }

    @Test
    fun `given each skin tone, when finding the standard look, then brown hair for the lighter three, else black`() {
        assertEquals(
            listOf("brown", "brown", "brown", "black", "black"),
            SkinTone.entries.map { DadAppearance.standard(it).hairColor.rawValue },
        )
        val dark =
            PlayerProfile(
                id = java.util.UUID(0, 1),
                children = emptyList(),
                heroClassID = "h",
                dadSkinTone = SkinTone.DARK,
            )
        assertEquals(DadAppearance(hairColor = DadAppearance.HairColor.BLACK), dark.dadAppearance)
    }
}

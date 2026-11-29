package app.dadsaga.data

import app.dadsaga.domain.Audience
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Skill
import app.dadsaga.domain.WorldSpan
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class MappingTests {
    private val text = LocalizedTextDto(el = "α", en = "a")

    private fun quest(skill: String = "care") =
        QuestDto(id = "q", worldID = "w", title = text, description = text, skill = skill, xp = 10, minAgeMonths = 0)

    private fun world(
        beforeBirth: Boolean? = null,
        min: Int? = null,
        max: Int? = null,
    ) = WorldDto(
        id = "w",
        order = 1,
        title = text,
        tagline = text,
        beforeBirth = beforeBirth,
        minAgeMonths = min,
        maxAgeMonths = max,
    )

    @Test
    fun `given a quest DTO with a known skill, when mapping, then the Domain quest has that skill`() {
        val quest = quest(skill = "resilience").toDomain()

        assertEquals(Skill.RESILIENCE, quest.skill)
        assertEquals(LocalizedText(el = "α", en = "a"), quest.title)
    }

    @Test
    fun `given a quest DTO with a medical tip, when mapping, then the tip keeps its steps and medical flag`() {
        val tip = QuestTipDto(title = text, steps = listOf(text, LocalizedTextDto(el = "β", en = "b")), medical = true)

        val quest = quest().copy(tip = tip, evergreen = true).toDomain()

        assertEquals(listOf("a", "b"), quest.tip?.steps?.map { it.en })
        assertEquals(true, quest.tip?.isMedical)
        assertTrue(quest.isEvergreen)
    }

    @Test
    fun `given a quest DTO without tip or flags, when mapping, then every default is the Swift core's`() {
        val quest = quest().toDomain()

        assertNull(quest.tip)
        assertFalse(quest.isEvergreen)
        assertFalse(quest.isRetired)
        assertTrue(quest.isWeekly)
        assertTrue(quest.onlyFor.isEmpty())
        assertTrue(quest.formerIDs.isEmpty())
    }

    @Test
    fun `given a quest DTO with weekly false, when mapping, then it is left out of the weekly pick`() {
        assertFalse(quest().copy(weekly = false).toDomain().isWeekly)
    }

    @Test
    fun `given DTOs with former ids, when mapping, then the Domain items keep them`() {
        assertEquals(listOf("q-old"), quest().copy(formerIDs = listOf("q-old")).toDomain().formerIDs)

        val hero =
            HeroClassDto(id = "h", order = 1, title = text, tagline = text, look = "hero", formerIDs = listOf("h-old"))

        assertTrue(hero.toDomain().has("h-old"))
    }

    @Test
    fun `given a quest DTO with an unknown skill, when mapping, then unknownSkill names the quest and the word`() {
        val error = assertThrows<ContentDataError> { quest(skill = "juggling").toDomain() }

        assertEquals(ContentDataError.UnknownSkill(itemID = "q", skill = "juggling"), error)
    }

    @Test
    fun `given a skill in another case, when mapping, then it is unknown`() {
        val error = assertThrows<ContentDataError> { quest(skill = "Care").toDomain() }

        assertEquals(ContentDataError.UnknownSkill(itemID = "q", skill = "Care"), error)
    }

    @Test
    fun `given a curve DTO with an unknown skill, when mapping, then the item named is the file, skills`() {
        val error = assertThrows<ContentDataError> { SkillCurveDto(skill = "juggling", halfGrownXP = 100).toDomain() }

        assertEquals(ContentDataError.UnknownSkill(itemID = "skills", skill = "juggling"), error)
    }

    @Test
    fun `given audiences, when mapping, then each word is read exactly and an unknown one names the card`() {
        val quest = quest().copy(onlyFor = listOf("youngerSibling", "partner", "partner")).toDomain()

        assertEquals(setOf(Audience.PARTNER, Audience.YOUNGER_SIBLING), quest.onlyFor)

        val error = assertThrows<ContentDataError> { quest().copy(onlyFor = listOf("partner", "Partner")).toDomain() }

        assertEquals(ContentDataError.UnknownAudience(itemID = "q", audience = "Partner"), error)
    }

    @Test
    fun `given a world before birth without ages, or with a first month, when mapping, then it has that span`() {
        assertEquals(WorldSpan.BeforeBirth, world(beforeBirth = true).toDomain().span)
        assertEquals(WorldSpan.Months(min = 0, max = 5), world(min = 0, max = 5).toDomain().span)
        assertEquals(WorldSpan.Months(min = 6, max = null), world(beforeBirth = false, min = 6).toDomain().span)
    }

    @Test
    fun `given a world before birth with ages, or one without a first month, when mapping, then invalidWorldAges`() {
        val worlds =
            listOf(
                world(beforeBirth = true, min = 0),
                world(beforeBirth = true, max = 5),
                world(),
                world(beforeBirth = false),
                world(max = 5),
            )

        for (world in worlds) {
            val error = assertThrows<ContentDataError>(world.toString()) { world.toDomain() }

            assertEquals(ContentDataError.InvalidWorldAges(worldID = "w"), error)
        }
    }
}

package app.dadsaga.localization

import app.dadsaga.domain.Skill
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SkillNameTests {
    @Test
    fun `given each skill, when named, then it is its own string`() {
        assertEquals(
            listOf(Strings.care, Strings.play, Strings.patience, Strings.resilience),
            listOf(Skill.CARE, Skill.PLAY, Skill.PATIENCE, Skill.RESILIENCE).map(::skillName),
        )
    }
}

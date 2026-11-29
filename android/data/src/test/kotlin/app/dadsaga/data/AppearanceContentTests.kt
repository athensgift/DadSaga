package app.dadsaga.data

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.DadAppearance.Part
import app.dadsaga.domain.DadAppearanceOption
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillCurve
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** The look options' content, as the Swift suite "Look options content". */
class AppearanceContentTests {
    private val text = LocalizedText(el = "x", en = "x")

    /** Every option the Domain knows, as the content would list it. */
    private val allOptions: List<DadAppearanceOption> =
        Part.entries.flatMap { part -> DadAppearance.optionIDs(part).map { DadAppearanceOption(part, it, text) } }

    private fun validate(options: List<DadAppearanceOption>) =
        ContentValidator.validate(
            ContentCatalog(
                worlds = emptyList(),
                quests = emptyList(),
                bosses = emptyList(),
                firsts = emptyList(),
                skillCurves = Skill.entries.map { SkillCurve(it, halfGrownXP = 100) },
                appearanceOptions = options,
            ),
        )

    @Test
    fun `given an option DTO with an unknown part, when mapping, then unknownAppearanceOption is thrown`() {
        val dto = AppearanceOptionDto(part = "hat", id = "cap", title = LocalizedTextDto(el = "α", en = "a"))

        val error = assertThrows<ContentDataError> { dto.toDomain() }

        assertEquals(ContentDataError.UnknownAppearanceOption(part = "hat", id = "cap"), error)
    }

    @Test
    fun `given every option once, when validating, then it passes`() {
        validate(allOptions)
    }

    @Test
    fun `given a beard the app can't draw, when validating, then unknownAppearanceOption is thrown`() {
        val error =
            assertThrows<ContentDataError> {
                validate(allOptions + DadAppearanceOption(Part.BEARD, "goatee", text))
            }

        assertEquals(ContentDataError.UnknownAppearanceOption(part = "beard", id = "goatee"), error)
    }

    @Test
    fun `given no name for round glasses, when validating, then missingAppearanceOption is thrown`() {
        val error =
            assertThrows<ContentDataError> {
                validate(
                    allOptions.filterNot { it.part == Part.GLASSES && it.id == "round" },
                )
            }

        assertEquals(ContentDataError.MissingAppearanceOption(part = "glasses", id = "round"), error)
    }

    @Test
    fun `given short hair listed twice, when validating, then duplicateID is thrown for that part`() {
        val error =
            assertThrows<ContentDataError> { validate(allOptions + DadAppearanceOption(Part.HAIR, "short", text)) }

        assertEquals(ContentDataError.DuplicateID("hair.short"), error)
    }
}

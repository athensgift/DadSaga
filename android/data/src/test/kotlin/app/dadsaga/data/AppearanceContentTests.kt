package app.dadsaga.data

import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.LookOption
import app.dadsaga.domain.LookPart
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillCurve
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** The look options' content, as the Swift suite "Look options content". */
class AppearanceContentTests {
    private val text = LocalizedText(el = "x", en = "x")

    /** Every option the Domain knows, as the content would list it. */
    private val allOptions: List<LookOption> =
        LookPart.entries.flatMap { part -> part.optionIDs.map { LookOption(part, it, text) } }
    private val beard = LookPart.Dad(DadAppearance.Part.BEARD)
    private val glasses = LookPart.Dad(DadAppearance.Part.GLASSES)
    private val hair = LookPart.Dad(DadAppearance.Part.HAIR)

    private fun validate(options: List<LookOption>) =
        ContentValidator.validate(
            ContentCatalog(
                worlds = emptyList(),
                quests = emptyList(),
                bosses = emptyList(),
                firsts = emptyList(),
                skillCurves = Skill.entries.map { SkillCurve(it, halfGrownXP = 100) },
                lookOptions = options,
            ),
        )

    @Test
    fun `given an option DTO with an unknown part, when mapping, then unknownAppearanceOption is thrown`() {
        val dto = LookOptionDto(part = "hat", id = "cap", title = LocalizedTextDto(el = "α", en = "a"))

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
                validate(allOptions + LookOption(beard, "braided", text))
            }

        assertEquals(ContentDataError.UnknownAppearanceOption(part = "beard", id = "braided"), error)
    }

    @Test
    fun `given no name for round glasses, when validating, then missingAppearanceOption is thrown`() {
        val error =
            assertThrows<ContentDataError> {
                validate(
                    allOptions.filterNot { it.part == glasses && it.id == "round" },
                )
            }

        assertEquals(ContentDataError.MissingAppearanceOption(part = "glasses", id = "round"), error)
    }

    @Test
    fun `given short hair listed twice, when validating, then duplicateID is thrown for that part`() {
        val error =
            assertThrows<ContentDataError> { validate(allOptions + LookOption(hair, "short", text)) }

        assertEquals(ContentDataError.DuplicateID("hair.short"), error)
    }

    /** A child's part has the dad's words but a list of its own (ADR-0131 §3). */
    @Test
    fun `given a child's part, when an option is the dad's, missing or listed twice, then the error names the part`() {
        val childHair = LookPart.Child(ChildLook.Part.HAIR)
        val childGlasses = LookPart.Child(ChildLook.Part.GLASSES)
        val accessory = LookPart.Child(ChildLook.Part.ACCESSORY)

        assertEquals(
            ContentDataError.UnknownAppearanceOption(part = "childHair", id = "bun"),
            assertThrows<ContentDataError> { validate(allOptions + LookOption(childHair, "bun", text)) },
        )
        assertEquals(
            ContentDataError.MissingAppearanceOption(part = "childGlasses", id = "none"),
            assertThrows<ContentDataError> {
                validate(allOptions.filterNot { it.part == childGlasses && it.id == "none" })
            },
        )
        assertEquals(
            ContentDataError.DuplicateID("childAccessory.bow"),
            assertThrows<ContentDataError> { validate(allOptions + LookOption(accessory, "bow", text)) },
        )
    }
}

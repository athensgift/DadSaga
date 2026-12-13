package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
import app.dadsaga.data.ContractValues.child
import app.dadsaga.data.ContractValues.day
import app.dadsaga.data.ContractValues.edit
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProfileRules
import app.dadsaga.domain.ProfileValidationError
import app.dadsaga.domain.ProfileValidationException
import app.dadsaga.domain.SkinTone
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * `contract/rules/profile-rules.json`, recorded by the Swift suite of the same name: what makes a profile or an edit
 * acceptable before it is stored. Names are trimmed as Foundation trims them, and of two problems the one Swift checks
 * first is the error. A case that passes writes its answer, one that doesn't its `error`.
 */
class ContractProfileRulesTests {
    private val recorded = Contract.json("rules/profile-rules.json")

    @Test
    fun `given profiles, edits, sizes and hero edits, when validating, then each is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.PROFILE_RULES) {
            assertNull(firstDifference(recorded, replayed(recorded, ::answer)))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun answer(
        section: String,
        case: JsonObject,
    ): JsonObject =
        when (section) {
            "profiles" -> {
                val profile =
                    PlayerProfile(
                        id = UUID(0, 0),
                        children = case.cases("children").map(::child),
                        heroClassID = case.requireString("heroClassID"),
                    )
                val (valid, error) =
                    outcome { ProfileRules.validated(profile, day(case.requireString("today")), heroClasses(case)) }
                case.answered(
                    listOf("name", "today", "children", "heroClassID", "heroClasses"),
                    "validChildren" to valid?.let { ContractValues.json(it.children) },
                    "error" to error,
                )
            }

            "edits" -> {
                val family = case.cases("family").map(::child)
                val edit = edit(case.getValue("edit").jsonObject)
                val (valid, error) = outcome { ProfileRules.validated(edit, family, day(case.requireString("today"))) }
                case.answered(
                    listOf("name", "today", "family", "edit"),
                    "validated" to valid?.let { ContractValues.json(it) },
                    "error" to error,
                )
            }

            "sizes" -> {
                val (_, error) = outcome { ProfileRules.checkSize(case.requireInt("count"), case.requireInt("added")) }
                case.answered(listOf("count", "added"), "error" to error)
            }

            "heroEdits" -> {
                val edit = heroEdit(case.getValue("edit").jsonObject)
                val (valid, error) = outcome { ProfileRules.validated(edit, heroClasses(case)) }
                case.answered(
                    listOf("name", "edit", "heroClasses"),
                    "validated" to valid?.let { json(it) },
                    "error" to error,
                )
            }

            else -> {
                error("No replay for the section $section")
            }
        }

    /** The answer, or the error written as `{code, id?}`. Any other throwable fails the replay. */
    private fun <T> outcome(rule: () -> T): Pair<T?, JsonElement?> =
        try {
            rule() to null
        } catch (refusal: ProfileValidationException) {
            null to json(refusal.error)
        }

    private fun json(error: ProfileValidationError): JsonObject {
        val (code, id) =
            when (error) {
                ProfileValidationError.NoChildren -> "noChildren" to null
                ProfileValidationError.TooManyChildren -> "tooManyChildren" to null
                ProfileValidationError.EmptyChildName -> "emptyChildName" to null
                ProfileValidationError.BirthDateInFuture -> "birthDateInFuture" to null
                is ProfileValidationError.UnknownHeroClass -> "unknownHeroClass" to error.heroClassID
            }
        return JsonObject(emptyMap()).answered(emptyList(), "code" to json(code), "id" to json(id))
    }

    /** The hero classes as a case writes them: the ids the rules read, the rest filled in. */
    private fun heroClasses(case: JsonObject): List<HeroClass> =
        case.cases("heroClasses").mapIndexed { index, hero ->
            HeroClass(
                id = hero.requireString("id"),
                order = index + 1,
                title = filler,
                tagline = filler,
                look = "hero",
                formerIDs = hero.getValue("formerIDs").jsonArray.map { it.jsonPrimitive.content },
            )
        }

    private fun heroEdit(json: JsonObject): HeroEdit =
        HeroEdit(
            heroClassID = json.string("heroClassID"),
            dadSkinTone = json.string("dadSkinTone")?.let { raw -> SkinTone.entries.single { it.rawValue == raw } },
            hair = json.string("hair")?.let { raw -> DadAppearance.Hair.entries.single { it.rawValue == raw } },
            hairColor =
                json.string("hairColor")?.let { raw -> DadAppearance.HairColor.entries.single { it.rawValue == raw } },
            beard = json.string("beard")?.let { raw -> DadAppearance.Beard.entries.single { it.rawValue == raw } },
            glasses =
                json.string("glasses")?.let { raw ->
                    DadAppearance.Glasses.entries.single { it.rawValue == raw }
                },
        )

    private fun json(edit: HeroEdit): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "heroClassID" to json(edit.heroClassID),
            "dadSkinTone" to json(edit.dadSkinTone?.rawValue),
            "hair" to json(edit.hair?.rawValue),
            "hairColor" to json(edit.hairColor?.rawValue),
            "beard" to json(edit.beard?.rawValue),
            "glasses" to json(edit.glasses?.rawValue),
        )

    private companion object {
        val filler = LocalizedText(el = "x", en = "x")
    }
}

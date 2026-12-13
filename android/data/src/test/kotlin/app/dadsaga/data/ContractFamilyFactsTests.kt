package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
import app.dadsaga.data.ContractValues.day
import app.dadsaga.domain.Child
import app.dadsaga.domain.FamilyFacts
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.uuidString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * `contract/rules/family-facts.json`, recorded by the Swift suite of the same name: who a card is for (ADR-0053 §4).
 * Each family's facts are asked for each child, then for each removed child, in order.
 */
class ContractFamilyFactsTests {
    private val recorded = Contract.json("rules/family-facts.json")

    @Test
    fun `given the families, when finding each child's facts, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.FAMILY_FACTS) {
            assertNull(firstDifference(recorded, replayed(recorded, ::answer)))
        }
    }

    @Test
    fun `given the recorded file, when reading its families, then there are some`() {
        assertTrue(recorded.cases("families").isNotEmpty())
    }

    private fun answer(
        section: String,
        case: JsonObject,
    ): JsonObject {
        check(section == "families") { "No replay for the section $section" }
        val profile =
            PlayerProfile(
                id = UUID(0, 0),
                children = case.cases("children").map(::child),
                heroClassID = "h",
                hasPartner = case.bool("hasPartner"),
                removedChildren = case.cases("removedChildren").map(::child),
            )
        val facts =
            (profile.children + profile.removedChildren).map { child ->
                val facts = FamilyFacts.of(profile, child)
                JsonObject(
                    mapOf(
                        "childID" to checkNotNull(json(child.id.uuidString)),
                        "hasPartner" to json(facts.hasPartner),
                        "hasOlderSibling" to json(facts.hasOlderSibling),
                        "hasYoungerSibling" to json(facts.hasYoungerSibling),
                    ),
                )
            }
        return case.answered(listOf("hasPartner", "children", "removedChildren"), "facts" to JsonArray(facts))
    }

    private fun child(member: JsonObject): Child =
        Child(
            id = UUID.fromString(member.requireString("id")),
            name = "",
            birthDay = member.string("birthDay")?.let(::day),
        )
}

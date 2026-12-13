package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.data.ContractValues.child
import app.dadsaga.data.ContractValues.edit
import app.dadsaga.domain.FamilyEdit
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/family-edits.json`, recorded by the Swift suite of the same name: what "My family" sends, the
 * difference from what it showed (ADR-0065 §4), and that difference laid on the family as it stands. Of a duplicated
 * id in what was shown, the first is compared; of two changes to one child, the last lands.
 */
class ContractFamilyEditTests {
    private val recorded = Contract.json("rules/family-edits.json")

    @Test
    fun `given what My family showed and saved, when finding and applying the edit, then it is what the file holds`() {
        ContractReplay.check(ContractReplay.FAMILY_EDITS) {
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
            "differences" -> {
                val edit =
                    FamilyEdit.of(
                        shown = case.cases("shown").map(::child),
                        shownHasPartner = case.bool("shownHasPartner"),
                        edited = case.cases("edited").map(::child),
                        editedHasPartner = case.bool("editedHasPartner"),
                    )
                case.answered(
                    listOf("name", "shown", "shownHasPartner", "edited", "editedHasPartner"),
                    "edit" to ContractValues.json(edit),
                    "isEmpty" to json(edit.isEmpty),
                )
            }

            "applied" -> {
                val family = case.cases("family").map(::child)
                case.answered(
                    listOf("name", "edit", "family"),
                    "result" to ContractValues.json(edit(case.getValue("edit").jsonObject).appliedTo(family)),
                )
            }

            else -> {
                error("No replay for the section $section")
            }
        }
}

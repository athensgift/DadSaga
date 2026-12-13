package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.text
import app.dadsaga.data.ContractValues.uuid
import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.FamilyMoments
import app.dadsaga.domain.uuidString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/family-moments.json`, recorded by the Swift suite of the same name: each child's legendary moments,
 * a first once per child whoever captured it, the earlier capture, the lower id at one instant (ADR-0065 §3.3).
 */
class ContractFamilyMomentsTests {
    private val recorded = Contract.json("rules/family-moments.json")
    private val catalog = ContractCatalog.load()

    @Test
    fun `given the sagas, when finding each child's moments, then they are what the recorded file holds`() {
        ContractReplay.check(ContractReplay.FAMILY_MOMENTS) {
            assertNull(firstDifference(recorded, replayed(recorded) { _, case -> answer(case) }))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun answer(case: JsonObject): JsonObject {
        val moments = FamilyMoments(events(case), catalog)
        val children =
            case.cases("children").map { child ->
                val id = uuid(child.requireString("childID"))
                child.answered(
                    listOf("childID"),
                    "capturedFirstIDs" to json(moments.capturedFirstIDs(id).sorted()),
                    "moments" to JsonArray(moments.moments(id).map(::moment)),
                )
            }
        return case.answered(listOf("name", "events"), "children" to JsonArray(children))
    }

    private fun moment(moment: CapturedMoment): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "eventID" to json(moment.eventID.uuidString),
            "authorID" to json(moment.authorID.uuidString),
            "firstID" to json(moment.first.id),
            "date" to json(text(moment.date)),
            "note" to json(moment.note),
            "photoIDs" to json(moment.photoIDs),
        )
}

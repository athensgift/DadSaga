package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.child
import app.dadsaga.data.ContractValues.event
import app.dadsaga.data.ContractValues.uuid
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SagaCopyRuleError
import app.dadsaga.domain.SagaCopyRuleException
import app.dadsaga.domain.SagaCopyRules
import app.dadsaga.domain.StoredSaga
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/saga-copy-rules.json`, recorded by the Swift suite of the same name: what a saga from a copy must
 * be whatever the copy's file is (ADR-0057 §7, ADR-0065 §5), which check refuses it first, and the photo ids a restore
 * replaces. The file's own limits are each format's, and Android's copy is its own (ADR-0084 §4).
 */
class ContractSagaCopyRulesTests {
    private val recorded = Contract.json("rules/saga-copy-rules.json")

    @Test
    fun `given the copy cases, when checking sagas and replacing photos, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.SAGA_COPY_RULES) {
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
    ): JsonObject {
        val saga = saga(case.getValue("saga").jsonObject)
        return when (section) {
            "checked" -> {
                case.answered(listOf("name", "saga"), "error" to refusal(saga)?.let(::code))
            }

            "photos" -> {
                val newIDs = case.getValue("newIDs").jsonObject.mapValues { it.value.jsonPrimitive.content }
                case.answered(
                    listOf("name", "saga", "newIDs"),
                    "photoIDs" to json(saga.photoIDs),
                    "replaced" to JsonArray(saga.replacingPhotoIDs(newIDs).events.map(ContractValues::json)),
                )
            }

            else -> {
                error("No replay for the section $section")
            }
        }
    }

    /** The hero, wardrobe and kept standing aren't recorded: no rule here reads them. */
    private fun saga(json: JsonObject): StoredSaga =
        StoredSaga(
            profile =
                PlayerProfile(
                    id = uuid(json.requireString("playerID")),
                    children = json.cases("children").map(::child),
                    heroClassID = "h",
                    removedChildren = json.cases("removedChildren").map(::child),
                ),
            events = json.cases("events").map(::event),
            outfit = Outfit(),
            kept = KeptStanding(),
        )

    private fun refusal(saga: StoredSaga): SagaCopyRuleError? =
        try {
            SagaCopyRules.checked(saga)
            null
        } catch (exception: SagaCopyRuleException) {
            exception.error
        }

    /** Swift's case name. */
    private fun code(error: SagaCopyRuleError): JsonObject =
        JsonObject(mapOf("code" to JsonPrimitive(codes.getValue(error))))

    private val codes =
        mapOf(
            SagaCopyRuleError.NO_CHILD to "noChild",
            SagaCopyRuleError.DUPLICATE_CHILD to "duplicateChild",
            SagaCopyRuleError.EMPTY_CHILD_NAME to "emptyChildName",
            SagaCopyRuleError.DUPLICATE_ENTRY to "duplicateEntry",
            SagaCopyRuleError.TOO_MANY_PHOTOS to "tooManyPhotos",
            SagaCopyRuleError.SHARED_PHOTO to "sharedPhoto",
        )
}

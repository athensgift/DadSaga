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
import app.dadsaga.data.ContractValues.day
import app.dadsaga.data.ContractValues.text
import app.dadsaga.domain.Child
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/child-age.json`, recorded by the Swift suite of the same name: the one age rule (ADR-0048 §2,
 * ADR-0053 §1). A missing `birthDay` is a child not born yet; a missing `ageMonths` is before the birth.
 */
class ContractChildAgeTests {
    private val recorded = Contract.json("rules/child-age.json")

    @Test
    fun `given the child age cases, when answering them, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.CHILD_AGE) {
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
        val child = Child(name = "", birthDay = case.string("birthDay")?.let(::day))
        return when (section) {
            "ages" -> {
                case.answered(
                    listOf("birthDay", "day"),
                    "ageMonths" to json(child.age(day(case.requireString("day"))).months),
                )
            }

            "dayAtMonths" -> {
                val day = child.day(atMonths = case.requireInt("atMonths"))
                case.answered(listOf("birthDay", "atMonths"), "day" to json(day?.let(::text)))
            }

            else -> {
                error("No replay for the section $section")
            }
        }
    }
}

package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
import app.dadsaga.data.ContractValues.outfit
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.GearRules
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Skill
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/gear-rules.json`, recorded by the Swift suite of the same name: gear by slot, then by the title that
 * brings each, an item no title brings last and the order given kept; what the hero wears, the best of a slot its
 * last, a choice named by a former id still worn, one of another slot never. `given` hands its gear inline, so a
 * renamed item can be other than its slot's best.
 */
class ContractGearRulesTests {
    private val recorded = Contract.json("rules/gear-rules.json")
    private val catalogs = mutableMapOf<String?, ContentCatalog>()

    @Test
    fun `given gear and outfits, when ordering and wearing it, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.GEAR_RULES) {
            assertNull(firstDifference(recorded, replayed(recorded, ::answer)))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun catalog(overlay: String?): ContentCatalog =
        catalogs.getOrPut(overlay) { ContractCatalog.load(overlay = overlay) }

    private fun answer(
        section: String,
        case: JsonObject,
    ): JsonObject =
        when (section) {
            "ordered" -> ordered(case)
            "equipped" -> equipped(case)
            "given" -> given(case)
            else -> error("No replay for the section $section")
        }

    private fun items(
        case: JsonObject,
        key: String,
        catalog: ContentCatalog,
    ): List<GearItem> =
        case.getValue(key).jsonArray.map {
            val id = it.jsonPrimitive.content
            checkNotNull(catalog.gearItem(id)) { "No gear $id" }
        }

    private fun ordered(case: JsonObject): JsonObject {
        val catalog = catalog(case.string("overlay"))
        val ordered = GearRules.ordered(items(case, "itemIDs", catalog), catalog)
        return case.answered(listOf("overlay", "itemIDs"), "orderedIDs" to json(ordered.map { it.id }))
    }

    private fun equipped(case: JsonObject): JsonObject {
        val earned = items(case, "earnedIDs", catalog(null))
        val worn = GearRules.equipped(earned, outfit(case.getValue("outfit").jsonObject))
        return case.answered(listOf("earnedIDs", "outfit"), "equippedIDs" to json(worn.map { it.id }))
    }

    private fun given(case: JsonObject): JsonObject {
        val earned =
            case.cases("earned").map { item ->
                GearItem(
                    id = item.requireString("id"),
                    skill = checkNotNull(Skill.of(item.requireString("skill"))),
                    look = "x",
                    title = LocalizedText("x", "x"),
                    formerIDs = item.getValue("formerIDs").jsonArray.map { it.jsonPrimitive.content },
                )
            }
        val worn = GearRules.equipped(earned, outfit(case.getValue("outfit").jsonObject))
        return case.answered(listOf("earned", "outfit"), "equippedIDs" to json(worn.map { it.id }))
    }
}

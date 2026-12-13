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
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.kept
import app.dadsaga.data.ContractValues.player
import app.dadsaga.data.ContractValues.titles
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.TitleRules
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/dad-standing.json`, recorded by the Swift suite of the same name: the title both thresholds reach,
 * the first of equal orders; a kept title that never goes down, an unknown one never replaced, a former id kept as
 * written; and the standing, its gear by slot and its news's gear in title order.
 */
class ContractDadStandingTests {
    private val recorded = Contract.json("rules/dad-standing.json")
    private val catalogs = mutableMapOf<String?, ContentCatalog>()

    @Test
    fun `given cards, XP and kept titles, when finding the standing, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.DAD_STANDING) {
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
            "reached" -> reached(case)
            "orderTies" -> orderTie(case)
            "keeping" -> keeping(case)
            "standings" -> standing(case)
            "asOf" -> asOf(case)
            else -> error("No replay for the section $section")
        }

    private fun reached(case: JsonObject): JsonObject {
        val titles = catalog(case.string("overlay")).titles
        val title = TitleRules.reached(case.requireInt("cardsDone"), case.requireInt("xp"), titles)
        return case.answered(listOf("overlay", "cardsDone", "xp"), "titleID" to json(title?.id))
    }

    private fun orderTie(case: JsonObject): JsonObject {
        val titles = titles(case.getValue("titles").jsonArray)
        val title = TitleRules.reached(case.requireInt("cardsDone"), case.requireInt("xp"), titles)
        return case.answered(listOf("titles", "cardsDone", "xp"), "titleID" to json(title?.id))
    }

    private fun keeping(case: JsonObject): JsonObject {
        val kept = kept(case.getValue("kept").jsonObject)
        val result = kept.keeping(case.string("other"), catalog(case.string("overlay")))
        return case.answered(listOf("overlay", "kept", "other"), "result" to ContractValues.json(result))
    }

    private fun progress(
        case: JsonObject,
        catalog: ContentCatalog,
    ): DadProgress = DadProgress.of(player(case.requireString("playerID")), events(case), catalog)

    private fun standing(case: JsonObject): JsonObject {
        val catalog = catalog(case.string("overlay"))
        val standing = DadStanding.of(progress(case, catalog), catalog, kept(case.getValue("kept").jsonObject))
        return case.answered(
            listOf("name", "overlay", "playerID", "events", "kept"),
            "standing" to ContractValues.json(standing),
        )
    }

    private fun asOf(case: JsonObject): JsonObject {
        val catalog = catalog(case.string("overlay"))
        val standing = DadStanding.asOf(progress(case, catalog), catalog)
        return case.answered(
            listOf("name", "overlay", "playerID", "events"),
            "standing" to ContractValues.json(standing),
        )
    }
}

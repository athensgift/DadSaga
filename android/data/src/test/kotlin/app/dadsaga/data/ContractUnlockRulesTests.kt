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
import app.dadsaga.data.ContractValues.age
import app.dadsaga.data.ContractValues.day
import app.dadsaga.data.ContractValues.family
import app.dadsaga.data.ContractValues.text
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.UnlockRules
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/unlock-rules.json`, recorded by the Swift suite of the same name: what age paces and who a card is
 * for, on the fixture catalog and on two valid cases laid over it (ADR-0084 §3). No world is locked (ADR-0061 §3).
 */
class ContractUnlockRulesTests {
    private val recorded = Contract.json("rules/unlock-rules.json")
    private val catalogs = mutableMapOf<String?, ContentCatalog>()

    @Test
    fun `given the fixture catalog, when asking what is on offer, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.UNLOCK_RULES) {
            assertNull(firstDifference(recorded, replayed(recorded, ::answer)))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun catalog(overlay: String? = null): ContentCatalog =
        catalogs.getOrPut(overlay) { ContractCatalog.load(overlay = overlay) }

    private fun answer(
        section: String,
        case: JsonObject,
    ): JsonObject =
        when (section) {
            "ages" -> ages(case)
            "views" -> views(case)
            "offered" -> offered(case)
            "firstDays" -> firstDays(case)
            else -> error("No replay for the section $section")
        }

    private fun ages(case: JsonObject): JsonObject {
        val catalog = catalog(case.string("overlay"))
        val age = age(case)
        return case.answered(
            listOf("overlay", "ageMonths"),
            "reachedWorlds" to json(UnlockRules.reachedWorlds(catalog, age).map { it.id }),
            "currentWorld" to json(UnlockRules.currentWorld(catalog, age)?.id),
            "isBeyondContent" to json(UnlockRules.isBeyondContent(catalog, age)),
            "aheadWorlds" to json(catalog.worlds.filter { UnlockRules.isAhead(it, age) }.map { it.id }),
            "firsts" to json(UnlockRules.firsts(catalog, age).map { it.id }),
        )
    }

    private fun views(case: JsonObject): JsonObject {
        val catalog = catalog()
        val age = age(case)
        val family = family(case)
        val worlds =
            catalog.worlds.map { world ->
                JsonObject(
                    mapOf(
                        "worldID" to checkNotNull(json(world.id)),
                        "quests" to json(UnlockRules.quests(world, catalog, age, family).map { it.id }),
                        "bosses" to json(UnlockRules.bosses(world, catalog, age, family).map { it.id }),
                    ),
                )
            }
        return case.answered(listOf("ageMonths", "family"), "worlds" to JsonArray(worlds))
    }

    private fun offered(case: JsonObject): JsonObject {
        val catalog = catalog()
        val age = age(case)
        val family = family(case)
        return case.answered(
            listOf("ageMonths", "family"),
            "quests" to json(catalog.quests.filter { UnlockRules.isOffered(it, catalog, age, family) }.map { it.id }),
            "bosses" to json(catalog.bosses.filter { UnlockRules.isOffered(it, catalog, age, family) }.map { it.id }),
        )
    }

    private fun firstDays(case: JsonObject): JsonObject {
        val first = checkNotNull(catalog().first(case.requireString("firstID")))
        val child = Child(name = "", birthDay = case.string("birthDay")?.let(::day))
        val today = day(case.requireString("today"))
        val dates =
            case.cases("dates").map { dating ->
                val canDate =
                    UnlockRules.canDate(
                        first.isBeforeBirth,
                        day(dating.requireString("day")),
                        child,
                        today,
                        current = dating.string("current")?.let(::day),
                    )
                dating.answered(listOf("day", "current"), "canDate" to json(canDate))
            }
        return case.answered(
            listOf("firstID", "birthDay", "today"),
            "earliestDay" to json(UnlockRules.earliestDay(first.isBeforeBirth, child, today)?.let(::text)),
            "dates" to JsonArray(dates),
        )
    }
}

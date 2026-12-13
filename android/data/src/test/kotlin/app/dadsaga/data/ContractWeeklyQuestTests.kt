package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
import app.dadsaga.data.ContractValues.calendar
import app.dadsaga.data.ContractValues.day
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.family
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.uuid
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.WeeklyQuest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/weekly-quest.json`, recorded by the Swift suite of the same name: the shuffle's rank over the
 * uppercase id, the week's pick walked from the birth week (ADR-0072), and whether this week's card was done. The
 * Swift core answers `calendars` under other calendar systems too; Android has only the Gregorian one.
 */
class ContractWeeklyQuestTests {
    private val recorded = Contract.json("rules/weekly-quest.json")
    private val catalogs = mutableMapOf<String?, ContentCatalog>()

    @Test
    fun `given the runs, when picking each week's quest, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.WEEKLY_QUEST) {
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
            "ranks" -> rank(case)
            "picks" -> picks(case, listOf("name", "overlay"))
            "calendars" -> picks(case, listOf("calendar"))
            "done" -> done(case)
            else -> error("No replay for the section $section")
        }

    private fun rank(case: JsonObject): JsonObject {
        val rank = WeeklyQuest.rank(case.requireString("questID"), uuid(case.requireString("childID")))
        return case.answered(listOf("childID", "questID"), "rank" to json(ContractNumbers.hexText(rank)))
    }

    private fun picks(
        case: JsonObject,
        names: List<String>,
    ): JsonObject {
        val catalog = catalog(case.string("overlay"))
        val calendar = calendar(case)
        val child =
            Child(
                id = uuid(case.requireString("childID")),
                name = "",
                birthDay = case.string("birthDay")?.let(::day),
            )
        val family = family(case)
        val weeks =
            case.cases("weeks").map { week ->
                val interval = WeeklyQuest.week(instant(week.requireString("date")), calendar)
                val quest = WeeklyQuest.pick(child, family, catalog, interval, calendar)
                week.answered(listOf("date"), "questID" to json(quest?.id))
            }
        return case.answered(
            names + listOf("childID", "birthDay", "family", "zone", "firstWeekday"),
            "weeks" to JsonArray(weeks),
        )
    }

    private fun done(case: JsonObject): JsonObject {
        val quest = checkNotNull(catalog(null).quest(case.requireString("questID")))
        val week = WeeklyQuest.week(instant(case.requireString("date")), calendar(case))
        val done = WeeklyQuest.isDone(quest, uuid(case.requireString("childID")), week, events(case))
        return case.answered(
            listOf("name", "questID", "childID", "zone", "firstWeekday", "date", "events"),
            "done" to json(done),
        )
    }
}

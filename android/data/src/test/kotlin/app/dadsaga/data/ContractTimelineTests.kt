package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.text
import app.dadsaga.domain.Timeline
import app.dadsaga.domain.TimelineEntry
import app.dadsaga.domain.uuidString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/timeline.json`, recorded by the Swift suite of the same name: the family's history, newest first,
 * with former ids under the current one and unknown cards left out. Equal instants order by the uppercase string,
 * never by Java's `UUID.compareTo`.
 */
class ContractTimelineTests {
    private val recorded = Contract.json("rules/timeline.json")
    private val catalog = ContractCatalog.load()

    @Test
    fun `given the sagas, when listing their timelines, then each is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.TIMELINE) {
            assertNull(firstDifference(recorded, replayed(recorded) { _, case -> answer(case) }))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun answer(case: JsonObject): JsonObject {
        val entries = Timeline.entries(events(case), catalog).map(::entry)
        return case.answered(listOf("name", "events"), "entries" to JsonArray(entries))
    }

    private fun entry(entry: TimelineEntry): JsonObject {
        val (kind, contentID) =
            when (val kind = entry.kind) {
                is TimelineEntry.Kind.Quest -> "quest" to kind.quest.id
                is TimelineEntry.Kind.Boss -> "boss" to kind.boss.id
                is TimelineEntry.Kind.First -> "first" to kind.first.id
            }
        return JsonObject(emptyMap()).answered(
            emptyList(),
            "id" to json(entry.id.uuidString),
            "authorID" to json(entry.authorID.uuidString),
            "kind" to json(kind),
            "contentID" to json(contentID),
            "childID" to json(entry.childID.uuidString),
            "date" to json(text(entry.date)),
            "note" to json(entry.note),
            "photoIDs" to json(entry.photoIDs),
            "xp" to json(entry.xp),
        )
    }
}

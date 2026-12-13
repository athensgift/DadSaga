package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.kind
import app.dadsaga.data.ContractValues.player
import app.dadsaga.data.ContractValues.uuid
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SkillGrowth
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/dad-progress.json`, recorded by the Swift suite of the same name: each player's progress from their
 * own entries alone, asked as that player's own phone asks it (ADR-0065 §3.5), with no children in the profile, so a
 * removed child's entries still count. A card's journal is its last counted entry with a note or photos, `""` and a
 * space included, under the current id; a skill's growth is its IEEE 754 bits.
 */
class ContractDadProgressTests {
    private val recorded = Contract.json("rules/dad-progress.json")
    private val catalog = ContractCatalog.load()

    @Test
    fun `given the sagas, when counting each player's progress, then it is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.DAD_PROGRESS) {
            assertNull(firstDifference(recorded, replayed(recorded) { _, case -> answer(case) }))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun answer(case: JsonObject): JsonObject {
        val events = events(case)
        val players = case.cases("players").map { player(it, events, catalog) }
        return case.answered(listOf("name", "events"), "players" to JsonArray(players))
    }

    private fun player(
        case: JsonObject,
        events: List<ProgressEvent>,
        catalog: ContentCatalog,
    ): JsonObject {
        val progress = DadProgress.of(player(case.requireString("playerID")), events, catalog)
        val skills =
            SkillGrowth.all(progress, catalog).map {
                JsonObject(
                    mapOf(
                        "skill" to JsonPrimitive(it.skill.rawValue),
                        "value" to JsonPrimitive(fractionText(it.value)),
                    ),
                )
            }
        return case.answered(
            listOf("playerID"),
            "totalXP" to json(progress.totalXP),
            "cardsDone" to json(progress.cardsDone),
            "skillXP" to JsonObject(progress.skillXP.entries.associate { it.key.rawValue to JsonPrimitive(it.value) }),
            "skills" to JsonArray(skills),
            "allDefeatedBossIDs" to json(progress.allDefeatedBossIDs.sorted()),
            "children" to JsonArray(case.cases("children").map { child(it, progress) }),
        )
    }

    private fun child(
        case: JsonObject,
        progress: DadProgress,
    ): JsonObject {
        val childID = uuid(case.requireString("childID"))
        val worlds =
            case.cases("worlds").map { world ->
                val done =
                    progress.progress(
                        checkNotNull(catalog.world(world.requireString("worldID"))),
                        catalog,
                        childID,
                    )
                world.answered(
                    listOf("worldID"),
                    "questsDone" to json(done.questsDone),
                    "bossesDone" to json(done.bossesDone),
                )
            }
        val journals =
            case.cases("journals").map { journal ->
                val kind = kind(journal.requireString("kind"), journal.requireString("contentID"))
                journal.answered(
                    listOf("kind", "contentID"),
                    "journal" to progress.lastJournal(kind, childID)?.let(ContractValues::json),
                )
            }
        val completions = progress.questCompletions(childID).mapValues { JsonPrimitive(it.value) }
        return case.answered(
            listOf("childID"),
            "defeatedBossIDs" to json(progress.defeatedBossIDs(childID).sorted()),
            "questCompletions" to JsonObject(completions),
            "worlds" to JsonArray(worlds),
            "journals" to JsonArray(journals),
        )
    }
}

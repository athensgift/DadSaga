package app.dadsaga.data

import app.dadsaga.application.DefaultGetHomeOverviewUseCase
import app.dadsaga.application.DefaultGetTimelineUseCase
import app.dadsaga.application.FakeSagaOffers
import app.dadsaga.application.HomeOverview
import app.dadsaga.application.InMemoryStanding
import app.dadsaga.application.SpyOutfitRepository
import app.dadsaga.application.SpyProfileRepository
import app.dadsaga.application.SpyProgressRepository
import app.dadsaga.application.StoredWholeSaga
import app.dadsaga.application.StubContentRepository
import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
import app.dadsaga.data.ContractValues.child
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.kept
import app.dadsaga.data.ContractValues.outfit
import app.dadsaga.data.ContractValues.strings
import app.dadsaga.data.ContractValues.text
import app.dadsaga.data.ContractValues.uuid
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.StoredSaga
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/screen-queries.json` (the fixture catalog) and `contract/smoke/screen-queries.json` (the bundled
 * content), recorded by the Swift suite of the same name through its use cases. Each saga seeds `:application`'s test
 * fixtures and is read through [DefaultGetHomeOverviewUseCase] and [DefaultGetTimelineUseCase], so a Swift change to
 * home's overview or the timeline's family filter fails here (ADR-0083 §6, ADR-0087 §6).
 */
class ContractScreenQueriesTests {
    private val recorded = Contract.json("rules/screen-queries.json")
    private val smoke = Contract.json("smoke/screen-queries.json")

    @Test
    fun `given the fixture catalog, when reading home and the timeline, then each is what the recorded file holds`() {
        ContractReplay.check(ContractReplay.SCREEN_QUERIES) {
            runTest { assertNull(firstDifference(recorded, replayed(recorded, ContractCatalog.load()))) }
        }
    }

    @Test
    fun `given the bundled content, when reading home and the timeline, then each is what the smoke file holds`() {
        ContractReplay.check(ContractReplay.SMOKE_SCREEN_QUERIES) {
            runTest { assertNull(firstDifference(smoke, replayed(smoke, BundledContentLoader.load()))) }
        }
    }

    @Test
    fun `given both recorded files, when reading them, then each has sagas, homes, overviews and timelines`() {
        listOf(recorded, smoke).forEach { file ->
            val sagas = file.cases("sagas")
            assertTrue(sagas.isNotEmpty())
            val childIDs =
                sagas.map {
                    it
                        .getValue("timeline")
                        .jsonObject
                        .getValue("childIDs")
                        .jsonArray
                }
            assertTrue(childIDs.any { it.isNotEmpty() } && childIDs.any { it.isEmpty() })
            val homes = sagas.flatMap { it.cases("homes") }
            assertTrue(homes.any { "overview" in it } && homes.any { "overview" !in it })
            val (offering, others) = homes.mapNotNull { it["overview"]?.jsonObject }.partition { "sagaOffer" in it }
            assertTrue(offering.isNotEmpty() && others.isNotEmpty())
        }
    }

    private suspend fun replayed(
        recorded: JsonObject,
        catalog: ContentCatalog,
    ): JsonObject = JsonObject(mapOf("sagas" to JsonArray(recorded.cases("sagas").map { answer(it, catalog) })))

    private suspend fun answer(
        case: JsonObject,
        catalog: ContentCatalog,
    ): JsonObject {
        val saga = case["saga"]?.jsonObject?.let(::saga)
        val content = StubContentRepository(catalog)
        val profiles = SpyProfileRepository().apply { saga?.let { seed(it.profile) } }
        val progress = SpyProgressRepository()
        saga?.events?.forEach { progress.add(it) }
        val outfit = SpyOutfitRepository(saga?.outfit ?: Outfit())
        val standing = InMemoryStanding(saga?.kept ?: KeptStanding())
        val timeline = DefaultGetTimelineUseCase(content, StoredWholeSaga(saga)).execute()
        val homes =
            case.cases("homes").map { home ->
                val zone = ContractValues.zone(home.requireString("zone"))
                val overview =
                    DefaultGetHomeOverviewUseCase(
                        content,
                        profiles,
                        progress,
                        outfit,
                        standing,
                        FakeSagaOffers(strings(home, "answered").toSet()),
                        timeZone = { zone },
                    ).execute(
                        home.string("childID")?.let(::uuid),
                        home.string("worldID"),
                        instant(home.requireString("instant")),
                    )
                home.answered(
                    listOf("childID", "worldID", "instant", "zone", "answered"),
                    "overview" to overview?.let(::json),
                )
            }
        return case.answered(
            listOf("name", "saga"),
            "timeline" to
                JsonObject(
                    mapOf(
                        "childIDs" to json(timeline.children.map { it.id.uuidString }),
                        "entryIDs" to json(timeline.entries.map { it.id.uuidString }),
                    ),
                ),
            "homes" to JsonArray(homes),
        )
    }

    /** A saga as the record writes it; its hero and look are read by no query, so the hero is any. */
    private fun saga(json: JsonObject): StoredSaga =
        StoredSaga(
            profile =
                PlayerProfile(
                    id = uuid(json.requireString("playerID")),
                    children = json.cases("children").map(::child),
                    heroClassID = "h",
                    hasPartner = json.bool("hasPartner"),
                    removedChildren = json.cases("removedChildren").map(::child),
                ),
            events = events(json),
            outfit = outfit(json.getValue("outfit").jsonObject),
            kept = kept(json.getValue("kept").jsonObject),
        )

    /** Sets ascending, a skill's value its bits, `worlds` the map's counts in the catalog's order. */
    private fun json(home: HomeOverview): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "childID" to json(home.child.id.uuidString),
            "today" to json(text(home.today)),
            "ageMonths" to json((home.adventure.age as? ChildAge.Months)?.months),
            "isBeyondContent" to json(home.adventure.isBeyondContent),
            "currentWorldID" to json(home.adventure.currentWorld?.id),
            "reachedWorldIDs" to json(home.adventure.reachedWorlds.map { it.id }),
            "shownWorldID" to json(home.shownWorld?.id),
            "isShowingCurrentWorld" to json(home.isShowingCurrentWorld),
            "isShowingWorldAhead" to json(home.isShowingWorldAhead),
            "family" to family(home),
            "questIDs" to json(home.quests.map { it.id }),
            "bossIDs" to json(home.bosses.map { it.id }),
            "situationalBossIDs" to json(home.situationalBosses.map { it.id }),
            "defeatedBossIDs" to json(home.defeatedBossIDs.sorted()),
            "capturedFirstIDs" to json(home.moments.capturedFirstIDs(home.child.id).sorted()),
            "totalXP" to json(home.progress.totalXP),
            "cardsDone" to json(home.progress.cardsDone),
            "skills" to skills(home),
            "titleID" to json(home.standing.title?.id),
            "news" to
                home.standing.news?.let { news ->
                    JsonObject(
                        mapOf("titleID" to JsonPrimitive(news.title.id), "gearIDs" to json(news.gear.map { it.id })),
                    )
                },
            "gearIDs" to json(home.standing.gear.map { it.id }),
            "equippedGearIDs" to json(home.equippedGear.map { it.id }),
            "worlds" to worlds(home),
            "sagaOffer" to home.sagaOffer?.let(ContractValues::json),
        )

    private fun family(home: HomeOverview): JsonObject =
        JsonObject(
            mapOf(
                "hasPartner" to json(home.family.hasPartner),
                "hasOlderSibling" to json(home.family.hasOlderSibling),
                "hasYoungerSibling" to json(home.family.hasYoungerSibling),
            ),
        )

    private fun skills(home: HomeOverview): JsonArray =
        JsonArray(
            home.skills.map {
                JsonObject(
                    mapOf(
                        "skill" to JsonPrimitive(it.skill.rawValue),
                        "value" to JsonPrimitive(fractionText(it.value)),
                    ),
                )
            },
        )

    private fun worlds(home: HomeOverview): JsonArray =
        JsonArray(
            home.catalog.worlds.map { world ->
                val done = home.progress.progress(world, home.catalog, home.child.id)
                JsonObject(
                    mapOf(
                        "worldID" to JsonPrimitive(world.id),
                        "questsDone" to JsonPrimitive(done.questsDone),
                        "bossesDone" to JsonPrimitive(done.bossesDone),
                    ),
                )
            },
        )
}

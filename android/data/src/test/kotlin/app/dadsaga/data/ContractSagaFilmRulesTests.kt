package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.int
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
import app.dadsaga.data.ContractValues.child
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.text
import app.dadsaga.data.ContractValues.uuid
import app.dadsaga.data.ContractValues.zone
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DateInterval
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.SagaOccasion
import app.dadsaga.domain.SagaOccasions
import app.dadsaga.domain.SagaPacing
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import app.dadsaga.domain.uuidString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/saga-film-rules.json`, recorded by the Swift suite of the same name: what a film can tell, when home
 * may offer one, whose an occasion's id is, and the film's pacing. The scenes cut from these come with the storyboard
 * (4.1b).
 */
class ContractSagaFilmRulesTests {
    private val recorded = Contract.json("rules/saga-film-rules.json")
    private val fixture = ContractCatalog.load()

    @Test
    fun `given the film cases, when reading periods and offers, then they are what the recorded file holds`() {
        ContractReplay.check(ContractReplay.SAGA_FILM_RULES) {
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
    ): JsonObject =
        when (section) {
            "intervals" -> intervals(case)
            "available" -> available(case)
            "offers" -> offers(case)
            "occasionIDs" -> occasionID(case)
            "pacing" -> pacing()
            else -> error("No replay for the section $section")
        }

    private fun intervals(case: JsonObject): JsonObject {
        val child = child(case.getValue("child").jsonObject)
        val now = instant(case.requireString("now"))
        val periods =
            case.cases("periods").map { asked ->
                val period = period(asked.getValue("period").jsonObject)
                val interval = period.interval(child, catalog(case), now, zone(case.requireString("zone")))
                asked.answered(listOf("period"), "interval" to interval?.let(::json))
            }
        return case.answered(listOf("name", "worlds", "zone", "child", "now"), "periods" to JsonArray(periods))
    }

    private fun available(case: JsonObject): JsonObject {
        val periods =
            SagaPeriod.available(
                child(case.getValue("child").jsonObject),
                events(case),
                catalog(case),
                instant(case.requireString("now")),
                zone(case.requireString("zone")),
            )
        return case.answered(
            listOf("name", "worlds", "zone", "child", "events", "now"),
            "periods" to JsonArray(periods.map(::json)),
        )
    }

    private fun offers(case: JsonObject): JsonObject {
        val children = case.cases("children").map(::child)
        val looks = case.cases("looks").map { look(it, case, children) }
        return case.answered(listOf("name", "worlds", "zone", "children", "events"), "looks" to JsonArray(looks))
    }

    private fun look(
        look: JsonObject,
        case: JsonObject,
        children: List<Child>,
    ): JsonObject {
        val events = events(case)
        val catalog = catalog(case)
        val now = instant(look.requireString("now"))
        val zone = zone(case.requireString("zone"))
        val answered = strings(look, "answered").toSet()
        val each =
            children.map { child ->
                JsonObject(emptyMap()).answered(
                    emptyList(),
                    "childID" to json(child.id.uuidString),
                    "occasion" to SagaOccasions.latest(child, events, catalog, now, zone, answered)?.let(::json),
                )
            }
        return look.answered(
            listOf("now", "answered"),
            "children" to JsonArray(each),
            "family" to SagaOccasions.latestForFamily(children, events, catalog, now, zone, answered)?.let(::json),
        )
    }

    private fun occasionID(case: JsonObject): JsonObject =
        case.answered(
            listOf("id", "childID"),
            "isOfChild" to json(SagaOccasion.isID(case.requireString("id"), uuid(case.requireString("childID")))),
        )

    private fun pacing(): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "opening" to json(fractionText(SagaPacing.OPENING)),
            "chapter" to json(fractionText(SagaPacing.CHAPTER)),
            "firstWithPhoto" to json(fractionText(SagaPacing.FIRST_WITH_PHOTO)),
            "firstWithoutPhoto" to json(fractionText(SagaPacing.FIRST_WITHOUT_PHOTO)),
            "boss" to json(fractionText(SagaPacing.BOSS)),
            "photo" to json(fractionText(SagaPacing.PHOTO)),
            "morePhotosPerEntry" to json(SagaPacing.MORE_PHOTOS_PER_ENTRY),
            "credits" to json(fractionText(SagaPacing.CREDITS)),
            "maxSeconds" to json(fractionText(SagaPacing.MAX_SECONDS)),
            "firstFloor" to json(fractionText(SagaPacing.FIRST_FLOOR)),
        )

    /** The fixture catalog, or its cards with the case's own worlds: no `min` is before birth, no `max` open-ended. */
    private fun catalog(case: JsonObject): ContentCatalog {
        if ("worlds" !in case) return fixture
        val text = LocalizedText("x", "x")
        val worlds =
            case.cases("worlds").map { world ->
                val span = world.int("min")?.let { WorldSpan.Months(it, world.int("max")) } ?: WorldSpan.BeforeBirth
                val formerIDs = strings(world, "formerIDs")
                World(world.requireString("id"), world.requireInt("order"), text, text, span, formerIDs)
            }
        return ContentCatalog(worlds, fixture.quests, fixture.bosses, fixture.firsts)
    }

    private fun strings(
        case: JsonObject,
        key: String,
    ): List<String> = case.getValue(key).jsonArray.map { it.jsonPrimitive.content }

    private fun period(json: JsonObject): SagaPeriod =
        when (val kind = json.requireString("kind")) {
            "year" -> SagaPeriod.Year(json.requireInt("number"))
            "world" -> SagaPeriod.World(json.requireString("worldID"))
            "everything" -> SagaPeriod.Everything
            else -> error("Not a period: $kind")
        }

    private fun json(period: SagaPeriod): JsonObject {
        val (kind, value) =
            when (period) {
                is SagaPeriod.Year -> "year" to ("number" to json(period.number))
                is SagaPeriod.World -> "world" to ("worldID" to json(period.id))
                SagaPeriod.Everything -> "everything" to null
            }
        return JsonObject(emptyMap()).answered(emptyList(), "kind" to json(kind), *listOfNotNull(value).toTypedArray())
    }

    /** An end that is open is a missing key. */
    private fun json(interval: DateInterval): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "start" to json(interval.start.takeUnless { it == DateInterval.DISTANT_PAST }?.let(::text)),
            "end" to json(interval.end.takeUnless { it == DateInterval.DISTANT_FUTURE }?.let(::text)),
        )

    private fun json(occasion: SagaOccasion): JsonObject {
        val kind =
            when (val kind = occasion.kind) {
                is SagaOccasion.Kind.Birthday -> listOf("kind" to json("birthday"), "years" to json(kind.years))
                is SagaOccasion.Kind.NewWorld -> listOf("kind" to json("newWorld"), "worldID" to json(kind.left.id))
            }
        return JsonObject(emptyMap()).answered(
            emptyList(),
            "id" to json(occasion.id),
            "answerIDs" to json(occasion.answerIDs.sorted()),
            "childID" to json(occasion.childID.uuidString),
            "date" to json(text(occasion.date)),
            "period" to json(occasion.period),
            *kind.toTypedArray(),
        )
    }
}

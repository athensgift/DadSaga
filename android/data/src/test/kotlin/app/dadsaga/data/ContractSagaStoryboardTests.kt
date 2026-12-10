package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.child
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.period
import app.dadsaga.data.ContractValues.player
import app.dadsaga.data.ContractValues.strings
import app.dadsaga.data.ContractValues.text
import app.dadsaga.data.ContractValues.worlds
import app.dadsaga.data.ContractValues.zone
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.PhotoRating
import app.dadsaga.domain.Quest
import app.dadsaga.domain.SagaCast
import app.dadsaga.domain.SagaPhotoChoice
import app.dadsaga.domain.SagaScene
import app.dadsaga.domain.SagaStoryboard
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.choosingPhotos
import app.dadsaga.domain.photoChoices
import app.dadsaga.domain.photosShownAlone
import app.dadsaga.domain.uuidString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/saga-storyboard.json`, recorded by the Swift suite of the same name: a film's scenes, how long each
 * lasts, and the further photos chosen for it. Every number of seconds is compared by its bits.
 */
class ContractSagaStoryboardTests {
    private val recorded = Contract.json("rules/saga-storyboard.json")

    @Test
    fun `given the film cases, when cutting them and choosing photos, then they are what the recorded file holds`() {
        ContractReplay.check(ContractReplay.SAGA_STORYBOARD) {
            assertNull(firstDifference(recorded, replayed(recorded) { _, case -> film(case) }))
        }
    }

    @Test
    fun `given the recorded file, when reading it, then it has films and choices`() {
        assertTrue(recorded.cases("films").any { it.cases("choices").isNotEmpty() })
    }

    private fun film(case: JsonObject): JsonObject {
        val storyboard =
            SagaStoryboard.make(
                events(case),
                SagaCast(player(case.requireString("heroID")), child(case.getValue("child").jsonObject)),
                period(case.getValue("period").jsonObject),
                catalog(worlds(case)),
                instant(case.requireString("now")),
                zone(case.requireString("zone")),
            )
        val choices = case.cases("choices").map { choice(it, checkNotNull(storyboard)) }
        return case.answered(
            listOf("name", "worlds", "zone", "child", "heroID", "events", "period", "now"),
            "storyboard" to storyboard?.let(::json),
            "choices" to JsonArray(choices),
        )
    }

    private fun choice(
        case: JsonObject,
        storyboard: SagaStoryboard,
    ): JsonObject {
        val ratings =
            case.cases("ratings").associate {
                val score = Double.fromBits(it.requireString("score").toULong(radix = 16).toLong())
                it.requireString("photoID") to PhotoRating(score, it.bool("isUtility"))
            }
        val unreadable = strings(case, "unreadable").toSet()
        return case.answered(
            listOf("name", "ratings", "unreadable"),
            "photoChoices" to JsonArray(storyboard.photoChoices(unreadable).map(::json)),
            "storyboard" to json(storyboard.choosingPhotos(ratings, unreadable)),
        )
    }

    private fun json(choice: SagaPhotoChoice): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "entryID" to json(choice.entryID.uuidString),
            "candidates" to json(choice.candidates),
            "chosen" to json(choice.chosen),
        )

    private fun json(storyboard: SagaStoryboard): JsonObject =
        JsonObject(emptyMap()).answered(
            emptyList(),
            "asOf" to json(text(storyboard.asOf)),
            "ageMonths" to json(storyboard.childAge.months),
            "spanStart" to json(text(storyboard.span.start)),
            "spanEnd" to json(text(storyboard.span.end)),
            "seconds" to json(fractionText(storyboard.seconds)),
            "scenes" to JsonArray(storyboard.scenes.map(::json)),
            "photosShownAlone" to json(storyboard.photosShownAlone.sorted()),
        )

    private fun json(scene: SagaScene): JsonObject {
        val (name, values) =
            when (val kind = scene.kind) {
                SagaScene.Kind.Opening -> {
                    "opening" to emptyList()
                }

                is SagaScene.Kind.Chapter -> {
                    "chapter" to listOf("worldID" to json(kind.world.id), "number" to json(kind.number))
                }

                is SagaScene.Kind.Entry -> {
                    "entry" to listOf("entryID" to json(kind.entry.id.uuidString))
                }

                is SagaScene.Kind.Photo -> {
                    "photo" to listOf("entryID" to json(kind.entry.id.uuidString), "photoID" to json(kind.id))
                }

                is SagaScene.Kind.Credits -> {
                    "credits" to
                        listOf(
                            "questsDone" to json(kind.credits.questsDone),
                            "bossesBeaten" to json(kind.credits.bossesBeaten),
                        )
                }
            }
        return JsonObject(emptyMap()).answered(
            emptyList(),
            "kind" to json(name),
            "seconds" to json(fractionText(scene.seconds)),
            *values.toTypedArray(),
        )
    }

    /** The recorder's own cards: the quest `q1`, the bosses `b1` to `b40` and the firsts `f1` to `f30`. */
    private fun catalog(worlds: List<World>): ContentCatalog {
        val x = LocalizedText("x", "x")
        return ContentCatalog(
            worlds = worlds,
            quests = listOf(Quest("q1", "w-cave", x, x, Skill.CARE, xp = 20, minAgeMonths = 0)),
            bosses =
                (1..40).map {
                    BossFight("b$it", "w-cave", x, x, emptyList(), x, Skill.CARE, xp = 100, minAgeMonths = 0)
                },
            firsts =
                (1..30).map {
                    FirstMoment("f$it", order = it, emoji = "x", title = x, xp = 30, companionTrait = null)
                },
        )
    }
}

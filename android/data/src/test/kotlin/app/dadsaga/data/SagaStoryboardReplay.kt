package app.dadsaga.data

import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.requireString
import app.dadsaga.data.ContractValues.child
import app.dadsaga.data.ContractValues.events
import app.dadsaga.data.ContractValues.instant
import app.dadsaga.data.ContractValues.period
import app.dadsaga.data.ContractValues.player
import app.dadsaga.data.ContractValues.strings
import app.dadsaga.data.ContractValues.worlds
import app.dadsaga.data.ContractValues.zone
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.PhotoRating
import app.dadsaga.domain.Quest
import app.dadsaga.domain.SagaCast
import app.dadsaga.domain.SagaStoryboard
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.choosingPhotos
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * The films of `contract/rules/saga-storyboard.json` made again from its inputs, as the Swift core's
 * `SagaStoryboardContract` makes them: for that file's replay, and for `saga-film-timing.json`'s, which times them.
 */
internal object SagaStoryboardReplay {
    /** A film case's storyboard; `null` when its period has no film. */
    fun storyboard(case: JsonObject): SagaStoryboard? =
        SagaStoryboard.make(
            events(case),
            SagaCast(player(case.requireString("heroID")), child(case.getValue("child").jsonObject)),
            period(case.getValue("period").jsonObject),
            catalog(worlds(case)),
            instant(case.requireString("now")),
            zone(case.requireString("zone")),
        )

    /** The film with a choice case's photos chosen. */
    fun choosing(
        case: JsonObject,
        storyboard: SagaStoryboard,
    ): SagaStoryboard {
        val ratings =
            case.cases("ratings").associate {
                val score = Double.fromBits(it.requireString("score").toULong(radix = 16).toLong())
                it.requireString("photoID") to PhotoRating(score, it.bool("isUtility"))
            }
        return storyboard.choosingPhotos(ratings, strings(case, "unreadable").toSet())
    }

    /** Every film of the file, and each of its photo choices as `"<film> / <choice>"`, in the file's order. */
    fun storyboards(recorded: JsonObject): List<Pair<String, SagaStoryboard>> =
        recorded.cases("films").flatMap { film ->
            val storyboard = storyboard(film) ?: return@flatMap emptyList()
            val name = film.requireString("name")
            listOf(name to storyboard) +
                film.cases("choices").map { "$name / ${it.requireString("name")}" to choosing(it, storyboard) }
        }

    /** The recorder's own cards: the quest `q1`, the bosses `b1` to `b40` and the firsts `f1` to `f30`. */
    fun catalog(worlds: List<World>): ContentCatalog {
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

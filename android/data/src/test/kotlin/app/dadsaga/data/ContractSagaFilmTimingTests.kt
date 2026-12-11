package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.requireString
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.domain.photoID
import app.dadsaga.filmkit.FilmClip
import app.dadsaga.filmkit.FilmColor
import app.dadsaga.filmkit.FilmPicture
import app.dadsaga.filmkit.FilmSpec
import app.dadsaga.filmkit.FilmTimeline
import app.dadsaga.filmkit.FilmTransition
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * `contract/rules/saga-film-timing.json`, recorded by the Swift suite of the same name: every film of
 * `saga-storyboard.json` in frames, with the fade each clip asks for and the one `:filmkit` gives it, and the film's
 * length (ADR-0118 §5). Also a few lengths on half a frame, rounded as Swift rounds.
 */
class ContractSagaFilmTimingTests {
    private val recorded = Contract.json("rules/saga-film-timing.json")
    private val storyboards = Contract.json("rules/saga-storyboard.json")

    @Test
    fun `given the film cases, when timing them in frames, then they are what the recorded file holds`() {
        ContractReplay.check(ContractReplay.SAGA_FILM_TIMING) {
            assertNull(firstDifference(recorded, replayed()))
        }
    }

    @Test
    fun `given the recorded file, when reading it, then a film is timed for each storyboard and choice`() {
        assertEquals(SagaStoryboardReplay.storyboards(storyboards).size, recorded.cases("films").size)
    }

    private fun replayed(): JsonObject {
        val framesPerSecond = FilmSpec.VERTICAL.framesPerSecond
        val rounding =
            recorded.cases("rounding").map { case ->
                val seconds = Double.fromBits(case.requireString("seconds").toULong(radix = 16).toLong())
                JsonObject(
                    mapOf(
                        "seconds" to json(fractionText(seconds)),
                        "frames" to json(SagaFilmTiming.frames(seconds, framesPerSecond)),
                    ).filterNotNullValues(),
                )
            }
        val films =
            SagaStoryboardReplay.storyboards(storyboards).map { (name, storyboard) ->
                film(
                    name,
                    SagaFilmTiming.clips(storyboard.scenes, framesPerSecond),
                    // With motion on, as recorded: Reduce Motion is checked by value in `:domain`.
                    SagaFilmTiming.glides(storyboard.scenes.map { it.photoID != null }, reduceMotion = false),
                )
            }
        return JsonObject(
            mapOf(
                "framesPerSecond" to json(framesPerSecond),
                "musicFadeOutSeconds" to json(fractionText(SagaFilmTiming.MUSIC_FADE_OUT_SECONDS)),
                "rounding" to JsonArray(rounding),
                "films" to JsonArray(films),
            ).filterNotNullValues(),
        )
    }

    private fun film(
        name: String,
        timed: List<SagaFilmTiming.Clip>,
        glides: List<SagaFilmTiming.Glide?>,
    ): JsonObject {
        val clips =
            timed.map { clip ->
                FilmClip(
                    clip.frames,
                    FilmPicture.Solid(FilmColor.BLACK),
                    transitionIn = clip.transitionFrames?.let(FilmTransition::Crossfade) ?: FilmTransition.Cut,
                )
            }
        return JsonObject(
            mapOf(
                "name" to json(name),
                "clips" to
                    JsonArray(
                        timed.zip(clips).zip(glides) { (timing, clip), glide ->
                            JsonObject(
                                mapOf(
                                    "frames" to json(clip.frames),
                                    "transitionFrames" to json(timing.transitionFrames),
                                    "fadeFrames" to timing.transitionFrames?.let { json(clip.fadeFrames) },
                                    "glide" to glide?.let { json(it.name.lowercase()) },
                                ).filterNotNullValues(),
                            )
                        },
                    ),
                "frameCount" to json(FilmTimeline(FilmSpec.VERTICAL, clips).frameCount),
            ).filterNotNullValues(),
        )
    }

    private fun Map<String, JsonElement?>.filterNotNullValues(): Map<String, JsonElement> =
        mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
}

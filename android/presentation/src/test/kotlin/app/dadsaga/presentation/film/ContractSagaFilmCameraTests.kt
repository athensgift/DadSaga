package app.dadsaga.presentation.film

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.filterNotNullValues
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.domain.PhotoFraming
import app.dadsaga.domain.PhotoRegion
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.filmkit.FilmCamera
import app.dadsaga.filmkit.FilmMotion
import app.dadsaga.filmkit.FilmSpec
import app.dadsaga.presentation.film.rendering.SagaFilmMotion
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/saga-film-camera.json`, recorded by the Swift suite of the same name: how a photo moves once it is
 * looked at, over photo shapes, both formats, subjects, glides and a child or not (ADR-0122 §2).
 */
class ContractSagaFilmCameraTests {
    private val recorded = Contract.json("rules/saga-film-camera.json")

    @Test
    fun `given the recorded cases, when aiming each photo's glide, then the cameras are the ones recorded`() {
        ContractReplay.check(ContractReplay.SAGA_FILM_CAMERA) {
            assertNull(firstDifference(recorded, replayed()))
        }
    }

    @Test
    fun `given the recorded file, when reading it, then it has cases`() {
        assertTrue(recorded.cases("cases").isNotEmpty())
    }

    /** The whole file rebuilt from its inputs, so a key Swift adds and Kotlin doesn't write fails (ADR-0122 §2). */
    private fun replayed(): JsonObject {
        val cases =
            recorded.cases("cases").map { case ->
                val glide = SagaFilmTiming.Glide.valueOf(case.requireString("glide").uppercase())
                val framing = case["subject"]?.jsonObject?.let(::framing)
                val motion =
                    SagaFilmMotion.motion(
                        glide,
                        framing,
                        case.requireInt("pictureWidth"),
                        case.requireInt("pictureHeight"),
                        FilmSpec(case.requireInt("filmWidth"), case.requireInt("filmHeight")),
                    ) as FilmMotion.KenBurns
                JsonObject(
                    mapOf(
                        "glide" to json(glide.name.lowercase()),
                        "subject" to framing?.let(::subject),
                        "pictureWidth" to json(case.requireInt("pictureWidth")),
                        "pictureHeight" to json(case.requireInt("pictureHeight")),
                        "filmWidth" to json(case.requireInt("filmWidth")),
                        "filmHeight" to json(case.requireInt("filmHeight")),
                        "start" to camera(motion.start),
                        "end" to camera(motion.end),
                    ).filterNotNullValues(),
                )
            }
        return JsonObject(
            mapOf(
                "subjectZoomLimit" to json(fractionText(SagaFilmMotion.SUBJECT_ZOOM_LIMIT)),
                "closeUp" to camera(SagaFilmMotion.CLOSE_UP),
                "cases" to JsonArray(cases),
            ).filterNotNullValues(),
        )
    }

    private fun framing(subject: JsonObject): PhotoFraming =
        PhotoFraming(
            PhotoRegion.of(
                fraction(subject.requireString("left")),
                fraction(subject.requireString("top")),
                fraction(subject.requireString("width")),
                fraction(subject.requireString("height")),
            ),
            subject.bool("showsChild"),
        )

    private fun subject(framing: PhotoFraming): JsonObject =
        JsonObject(
            mapOf(
                "left" to json(fractionText(framing.region.left))!!,
                "top" to json(fractionText(framing.region.top))!!,
                "width" to json(fractionText(framing.region.width))!!,
                "height" to json(fractionText(framing.region.height))!!,
                "showsChild" to json(framing.showsChild),
            ),
        )

    private fun fraction(text: String): Double = Double.fromBits(text.toULong(radix = 16).toLong())

    private fun camera(camera: FilmCamera): JsonObject =
        JsonObject(
            mapOf(
                "zoom" to json(fractionText(camera.zoom))!!,
                "centerX" to json(fractionText(camera.centerX))!!,
                "centerY" to json(fractionText(camera.centerY))!!,
            ),
        )
}

package app.dadsaga.presentation.film

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.bool
import app.dadsaga.contractreplay.cases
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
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
            assertEquals(recorded.getValue("subjectZoomLimit"), json(fractionText(SagaFilmMotion.SUBJECT_ZOOM_LIMIT)))
            assertEquals(recorded.getValue("closeUp"), camera(SagaFilmMotion.CLOSE_UP))
            val cases = recorded.cases("cases")
            assertTrue(cases.isNotEmpty())
            for (case in cases) {
                val motion =
                    SagaFilmMotion.motion(
                        SagaFilmTiming.Glide.valueOf(case.requireString("glide").uppercase()),
                        case["subject"]?.jsonObject?.let(::framing),
                        case.requireInt("pictureWidth"),
                        case.requireInt("pictureHeight"),
                        FilmSpec(case.requireInt("filmWidth"), case.requireInt("filmHeight")),
                    ) as FilmMotion.KenBurns
                assertEquals(case.getValue("start"), camera(motion.start), "$case")
                assertEquals(case.getValue("end"), camera(motion.end), "$case")
            }
        }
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

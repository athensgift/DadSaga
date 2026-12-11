package app.dadsaga.presentation.film.rendering

import app.dadsaga.domain.PhotoFraming
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.filmkit.FilmCamera
import app.dadsaga.filmkit.FilmMotion
import app.dadsaga.filmkit.FilmRegion
import app.dadsaga.filmkit.FilmSpec

/**
 * How a photo of the film moves once it is looked at (ADR-0037 §3, ADR-0047 §3): from the whole photo to its close-up,
 * or back. The Swift core's `SagaFilmMotion`, replayed against `contract/rules/saga-film-camera.json`.
 */
internal object SagaFilmMotion {
    /** How close the camera may come to a photo's subject. */
    const val SUBJECT_ZOOM_LIMIT = 1.4

    /**
     * Where a glide ends when the photo has no subject: a little closer, towards the upper middle, where faces usually
     * are. Near enough to the middle that the glide never moves a photo's edge into the frame.
     */
    val CLOSE_UP = FilmCamera(zoom = 1.12, centerX = 0.5, centerY = 0.45)

    /** The glide, aimed at the photo's subject when one was found: a photo that shows a child always glides in. */
    fun motion(
        glide: SagaFilmTiming.Glide,
        framing: PhotoFraming?,
        pictureWidth: Int,
        pictureHeight: Int,
        spec: FilmSpec,
    ): FilmMotion {
        if (framing == null) return motion(glide, CLOSE_UP)
        val subject = framing.region
        val closeUp =
            FilmCamera.closest(
                FilmRegion(subject.left, subject.top, subject.width, subject.height),
                pictureWidth.toDouble(),
                pictureHeight.toDouble(),
                spec,
                SUBJECT_ZOOM_LIMIT,
            )
        return motion(if (framing.showsChild) SagaFilmTiming.Glide.INWARD else glide, closeUp)
    }

    /** In, from the whole photo to its close-up, or out again. */
    fun motion(
        glide: SagaFilmTiming.Glide,
        closeUp: FilmCamera,
    ): FilmMotion =
        when (glide) {
            SagaFilmTiming.Glide.INWARD -> FilmMotion.KenBurns(FilmCamera(), closeUp)
            SagaFilmTiming.Glide.OUTWARD -> FilmMotion.KenBurns(closeUp, FilmCamera())
        }
}

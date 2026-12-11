package app.dadsaga.presentation.film.rendering

import android.graphics.Bitmap
import app.dadsaga.application.Soundtrack
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.filmkit.FilmClip
import app.dadsaga.filmkit.FilmColor
import app.dadsaga.filmkit.FilmMusic
import app.dadsaga.filmkit.FilmPicture
import app.dadsaga.filmkit.FilmSpec
import app.dadsaga.filmkit.FilmTimeline
import app.dadsaga.filmkit.FilmTransition
import app.dadsaga.filmkit.MusicSource
import app.dadsaga.presentation.film.SagaFilmCard
import app.dadsaga.presentation.film.SagaFilmScript

/**
 * Turns a film's script into what `:filmkit` writes, iOS's `SagaFilmTimelineBuilder`: one clip per scene, with its
 * photo, its card and how it moves (ADR-0037 §3). The same script always gives the same film.
 */
internal class SagaFilmTimelineBuilder(
    private val spec: FilmSpec,
    private val photos: SagaFilmPhotoLoader,
    /** A card's layer at the film's size, drawn when the encoder is about to need it. */
    private val drawCard: suspend (SagaFilmCard) -> Bitmap,
    private val music: (Soundtrack) -> MusicSource,
) {
    fun timeline(script: SagaFilmScript): FilmTimeline {
        val glides = SagaFilmTiming.glides(script.scenes.map { it.card.photoID != null }, script.reduceMotion)
        var previous: SagaFilmCard? = null
        val clips =
            script.scenes.zip(glides) { scene, glide ->
                val card = scene.card
                FilmClip(
                    frames = SagaFilmTiming.frames(scene.seconds, spec.framesPerSecond),
                    picture = picture(card, glide),
                    overlay = if (card.isPhotoAlone) null else ({ drawCard(card) }),
                    transitionIn = transition(previous, card),
                ).also { previous = card }
            }
        return FilmTimeline(spec, clips, FilmMusic(music(script.music), SagaFilmTiming.MUSIC_FADE_OUT_SECONDS))
    }

    /**
     * A photo, shown whole and gliding as `SagaFilmTiming.glides` says (one with a child always glides in, ADR-0047
     * §3); or black, which a card of words covers with its own ground. The glide is aimed once the photo is loaded.
     */
    private fun picture(
        card: SagaFilmCard,
        glide: SagaFilmTiming.Glide?,
    ): FilmPicture {
        val photoID = card.photoID ?: return FilmPicture.Solid(FilmColor.BLACK)
        return FilmPicture.Image { photos.photo(photoID, spec, glide) }
    }

    private fun transition(
        previous: SagaFilmCard?,
        card: SagaFilmCard,
    ): FilmTransition =
        if (previous == null) {
            FilmTransition.Cut
        } else {
            FilmTransition.Crossfade(SagaFilmTiming.transitionFrames(previous.isPhotoAlone, card.isPhotoAlone))
        }
}

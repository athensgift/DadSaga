package app.dadsaga.presentation.film.rendering

import app.dadsaga.application.SagaFilmFixture
import app.dadsaga.domain.SagaFilmTiming
import app.dadsaga.filmkit.FilmColor
import app.dadsaga.filmkit.FilmPicture
import app.dadsaga.filmkit.FilmSpec
import app.dadsaga.filmkit.FilmTransition
import app.dadsaga.filmkit.MusicSource
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.film.SagaFilmCard
import app.dadsaga.presentation.film.SagaFilmFormat
import app.dadsaga.presentation.film.SagaFilmScene
import app.dadsaga.presentation.film.SagaFilmScript
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The Swift core's `SagaFilmTimelineBuilder`: one clip per scene, its picture, its card and its fade (ADR-0037 §3). */
class SagaFilmTimelineBuilderTests {
    private val text = LocalizedText.Verbatim("x")
    private val source = MusicSource { error("not opened in a test") }
    private val tracks = mutableListOf<String>()

    private val builder =
        SagaFilmTimelineBuilder(
            FilmSpec.VERTICAL,
            SagaFilmPhotoLoader({ _, _ -> null }, { null }),
            drawCard = { error("not drawn in a test") },
            music = { track ->
                tracks += track.id
                source
            },
        )

    private fun script(vararg cards: SagaFilmCard) =
        SagaFilmScript(
            SagaFilmFormat.VERTICAL,
            reduceMotion = false,
            scenes = cards.map { SagaFilmScene(2.5, it) },
            music = SagaFilmFixture.music,
            title = "x – DadSaga",
        )

    @Test
    fun `given a film's scenes, when built, then each is a clip as long, cut in first, then fading`() {
        val timeline =
            builder.timeline(
                script(
                    SagaFilmCard.Chapter(text, text, text),
                    SagaFilmCard.Photo("a"),
                    SagaFilmCard.Photo("b"),
                    SagaFilmCard.First("👣", text, null, null, "c"),
                ),
            )

        assertEquals(listOf(75, 75, 75, 75), timeline.clips.map { it.frames })
        assertEquals(
            listOf(
                FilmTransition.Cut,
                FilmTransition.Crossfade(SagaFilmTiming.FADE_FRAMES),
                FilmTransition.Crossfade(SagaFilmTiming.MONTAGE_FADE_FRAMES),
                FilmTransition.Crossfade(SagaFilmTiming.FADE_FRAMES),
            ),
            timeline.clips.map { it.transitionIn },
        )
    }

    @Test
    fun `given cards of words and photos, when built, then words cover black and a photo alone has no card`() {
        val timeline =
            builder.timeline(
                script(
                    SagaFilmCard.Chapter(text, text, text),
                    SagaFilmCard.Photo("a"),
                    SagaFilmCard.Boss(text, text, null, "b"),
                ),
            )

        val (chapter, photo, boss) = timeline.clips
        assertEquals(FilmPicture.Solid(FilmColor.BLACK), chapter.picture)
        assertNotNull(chapter.overlay)
        assertTrue(photo.picture is FilmPicture.Image)
        assertNull(photo.overlay)
        assertTrue(boss.picture is FilmPicture.Image)
        assertNotNull(boss.overlay)
    }

    @Test
    fun `given the chosen track, when built, then it plays under the film and fades out over three seconds`() {
        val timeline = builder.timeline(script(SagaFilmCard.Photo("a")))

        assertEquals(listOf(SagaFilmFixture.music.id), tracks)
        assertSame(source, timeline.music?.source)
        assertEquals(SagaFilmTiming.MUSIC_FADE_OUT_SECONDS, timeline.music?.fadeOutSeconds)
    }
}

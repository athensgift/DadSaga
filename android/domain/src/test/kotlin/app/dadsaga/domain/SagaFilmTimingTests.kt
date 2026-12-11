package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The Swift core's `SagaFilmTimingTests`: a saga film's scenes in frames, and the fades between them. */
class SagaFilmTimingTests {
    private val fixtures = SagaFixtures()

    @Test
    fun `given seconds on a half frame, when counted, then the half goes up where rounding to even goes down`() {
        // 0.75 s × 30 is 22.5 frames: 23 away from zero, 22 to even.
        assertEquals(23, SagaFilmTiming.frames(0.75, 30))
        assertEquals(75, SagaFilmTiming.frames(2.5, 30))
    }

    @Test
    fun `given a scene shorter than a frame, when counted, then it still lasts one frame`() {
        assertEquals(1, SagaFilmTiming.frames(0.0001, 30))
        assertEquals(1, SagaFilmTiming.frames(0.0, 30))
    }

    @Test
    fun `given a first with further photos and a quest's photo, when timed, then photos alone fade in faster`() {
        val storyboard =
            fixtures.storyboard(
                listOf(
                    fixtures.first(1, months = 2, photos = listOf("a", "b", "c")),
                    fixtures.quest(months = 3, photos = listOf("d")),
                    fixtures.quest(months = 4),
                ),
            )

        val clips = SagaFilmTiming.clips(storyboard.scenes, 30)

        // Opening, the first over its cover, its two further photos, the walk with a photo, credits: one world, so no
        // chapter, and the walk without a photo isn't in the film.
        assertEquals(listOf(null, 12, 12, 9, 9, 12), clips.map { it.transitionFrames })
        // 3.5 s, 4.5 s, then 2.5 s for each photo alone, and 6 s of credits (SagaPacing).
        assertEquals(listOf(105, 135, 75, 75, 75, 180), clips.map { it.frames })
    }

    @Test
    fun `given each kind of scene, when asked, then only a further photo and a quest are photos alone`() {
        val storyboard =
            fixtures.storyboard(
                listOf(
                    fixtures.first(1, months = 2, photos = listOf("a", "b")),
                    fixtures.boss(1, months = 3, photos = listOf("c")),
                    fixtures.quest(months = 10, photos = listOf("d")),
                ),
            )

        val alone =
            storyboard.scenes.map { scene ->
                when (val kind = scene.kind) {
                    SagaScene.Kind.Opening -> "opening ${scene.showsPhotoAlone}"
                    is SagaScene.Kind.Chapter -> "chapter ${scene.showsPhotoAlone}"
                    is SagaScene.Kind.Entry -> "${kind.entry.coverPhotoID ?: "-"} ${scene.showsPhotoAlone}"
                    is SagaScene.Kind.Photo -> "${kind.id} ${scene.showsPhotoAlone}"
                    is SagaScene.Kind.Credits -> "credits ${scene.showsPhotoAlone}"
                }
            }

        assertEquals(
            listOf(
                "opening false",
                "chapter false",
                "a false",
                "b true",
                "c false",
                "chapter false",
                "d true",
                "credits false",
            ),
            alone,
        )
    }

    @Test
    fun `given photos between words, when gliding, then photos alternate in and out, inward first, words have none`() {
        val glides = SagaFilmTiming.glides(listOf(false, true, true, false, true, true), reduceMotion = false)
        assertEquals(
            listOf(null, SagaFilmTiming.Glide.INWARD, SagaFilmTiming.Glide.OUTWARD, null)
                + listOf(SagaFilmTiming.Glide.INWARD, SagaFilmTiming.Glide.OUTWARD),
            glides,
        )
    }

    @Test
    fun `given Reduce Motion, when gliding, then no photo moves`() {
        assertEquals(listOf(null, null, null), SagaFilmTiming.glides(listOf(true, false, true), reduceMotion = true))
    }

    @Test
    fun `given the music, when the film ends, then it fades out over three seconds`() {
        assertEquals(3.0, SagaFilmTiming.MUSIC_FADE_OUT_SECONDS)
    }
}

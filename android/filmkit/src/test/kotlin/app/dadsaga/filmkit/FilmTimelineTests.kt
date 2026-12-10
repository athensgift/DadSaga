package app.dadsaga.filmkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A film's clips, fades and motion, as the Swift core's `FilmTimeline` and `FrameCompositor` count them. */
class FilmTimelineTests {
    private val black = FilmPicture.Solid(FilmColor.BLACK)

    @Test
    fun `given fades of every length, when a clip asks for one, then at least its last frame is the clip alone`() {
        assertEquals(0, FilmClip(30, black).fadeFrames)
        assertEquals(12, FilmClip(30, black, transitionIn = FilmTransition.Crossfade(12)).fadeFrames)
        assertEquals(9, FilmClip(10, black, transitionIn = FilmTransition.Crossfade(12)).fadeFrames)
        assertEquals(0, FilmClip(1, black, transitionIn = FilmTransition.Crossfade(12)).fadeFrames)
        assertEquals(0, FilmClip(30, black, transitionIn = FilmTransition.Crossfade(-3)).fadeFrames)
    }

    @Test
    fun `given clips of no frames and of some, when timed, then each lasts a frame at least and the film their sum`() {
        val timeline =
            FilmTimeline(FilmSpec.VERTICAL, listOf(FilmClip(0, black), FilmClip(75, black), FilmClip(-2, black)))

        assertEquals(listOf(1, 75, 1), timeline.clips.map { it.frames })
        assertEquals(77, timeline.frameCount)
    }

    @Test
    fun `given no clips or a spec H264 can't take, when checked, then each is refused`() {
        assertThrows(FilmError.EmptyTimeline::class.java) { FilmTimeline(FilmSpec.VERTICAL, emptyList()).validate() }
        listOf(FilmSpec(1079, 1920), FilmSpec(0, 1920), FilmSpec(1080, 1920, framesPerSecond = 0)).forEach { spec ->
            assertFalse(spec.isEncodable, "$spec")
            assertThrows(
                FilmError.InvalidSpec::class.java,
            ) { FilmTimeline(spec, listOf(FilmClip(1, black))).validate() }
        }
        assertTrue(FilmSpec.WIDE.isEncodable)
    }

    @Test
    fun `given a glide in, when the clip plays, then the camera eases from the whole photo to the close-up`() {
        val closeUp = FilmCamera(1.12, 0.5, 0.45)
        val glide = FilmMotion.KenBurns(FilmCamera(), closeUp)

        assertEquals(FilmCamera(), glide.camera(0, 75))
        assertEquals(closeUp, glide.camera(74, 75))
        val middle = glide.camera(37, 75)
        assertEquals(1.06, middle.zoom, 1e-9)
        // Smoothstep: a quarter of the way in has moved less than a quarter.
        assertTrue(glide.camera(18, 75).zoom - 1 < 0.12 / 4)
        assertEquals(FilmCamera(), FilmMotion.Still.camera(40, 75))
        assertEquals(FilmCamera(), glide.camera(0, 1))
    }

    @Test
    fun `given a camera asked to zoom out past the whole photo, when made, then it stays at the whole photo`() {
        assertEquals(1.0, FilmCamera(0.5).zoom)
    }

    @Test
    fun `given a spec, when its sound's rates are not positive, then it can't be encoded`() {
        assertEquals(48_000, FilmSpec.VERTICAL.audioSampleRate)
        assertEquals(128_000, FilmSpec.VERTICAL.audioBitRate)
        assertTrue(FilmSpec.VERTICAL.isEncodable)
        assertFalse(FilmSpec.VERTICAL.copy(audioSampleRate = 0).isEncodable)
        assertFalse(FilmSpec.VERTICAL.copy(audioBitRate = -1).isEncodable)
    }

    @Test
    fun `given music, when its fade-out is negative or not a number, then the timeline is refused`() {
        val source = MusicSource { error("never opened") }
        val clips = listOf(FilmClip(30, black))

        FilmTimeline(FilmSpec.VERTICAL, clips, FilmMusic(source)).validate()
        FilmTimeline(FilmSpec.VERTICAL, clips, FilmMusic(source, fadeOutSeconds = 0.0)).validate()
        for (fade in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows(FilmError.InvalidFadeOut::class.java) {
                FilmTimeline(FilmSpec.VERTICAL, clips, FilmMusic(source, fade)).validate()
            }
        }
    }
}

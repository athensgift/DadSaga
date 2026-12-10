package app.dadsaga.filmkit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaFormat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/**
 * The frame writer on a device (ADR-0118 §6): a film of the golden's longest storyboard, written and read back frame
 * by frame. Run by hand on `spike36`: `./gradlew :filmkit:connectedDebugAndroidTest -q`.
 */
@RunWith(AndroidJUnit4::class)
class FilmReadBackTests {
    private val folder = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    @Test
    fun givenTheGoldensLongestFilmWithMusic_whenWrittenAndReadBack_thenEveryFrameIsThereOnceInOrderOverItsSound() =
        runBlocking<Unit> {
            val (name, clips) = TestFilms.longestGoldenFilm()
            // Twenty seconds of music at the bundled tracks' rate: looped five times and converted all the way.
            val tone = TestTones.wav(File(folder, "read-back.wav"), 20.0, 440.0, rate = 44_100)
            val timeline = TestFilms.timeline(clips, music = FilmMusic(MusicSource.of(tone), fadeOutSeconds = 3.0))
            val file = File(folder, "read-back.mp4")
            val progress = mutableListOf<Double>()

            FilmEncoder(TestFilms.marker).encode(timeline, file) { progress += it }
            val film = TestFilms.readBack(file)

            val count = timeline.frameCount
            assertEquals("$name: pictures in the file", count, film.numbers.size)
            val missing = (0 until count) - film.numbers.toSet()
            assertEquals("$name: missing frames", emptyList<Int>(), missing.take(20))
            assertEquals("$name: frames in order, each once", (0 until count).toList(), film.numbers)
            val late =
                film.times.withIndex().filter { (number, time) ->
                    abs(time - presentationMicros(number, 30)) >
                        TICK_US
                }
            assertEquals("$name: frames at the wrong time", emptyList<Any>(), late.take(10))
            assertEquals(1080, film.format.getInteger(MediaFormat.KEY_WIDTH))
            assertEquals(1920, film.format.getInteger(MediaFormat.KEY_HEIGHT))
            assertEquals(MediaFormat.MIMETYPE_VIDEO_AVC, film.format.getString(MediaFormat.KEY_MIME))
            assertEquals(count + 1, progress.size)
            assertTrue(progress.dropLast(1).all { it < 1 } && progress.last() == 1.0)
            assertEquals(progress, progress.sorted())
            // The music runs the film's whole length beside the pictures, and ends in its fade.
            val sound = TestTones.sound(file)
            assertEquals("$name: the sound's length", count / 30.0, sound.seconds, 0.1)
            val seconds = (1 until (count / 30 - 3)).map { sound.rms(it.toDouble(), it + 1.0) }
            assertTrue("$name: the quietest second is at ${seconds.min()}", seconds.min() > 0.3)
            assertTrue("$name: the ending", sound.rms(count / 30.0 - 0.3, count / 30.0 - 0.1) < 0.05)
            file.delete()
            tone.delete()
        }

    @Test
    fun givenAPhotoThatCantBeRead_whenWriting_thenItFailsWithThatErrorAndLeavesNoFile() =
        runBlocking<Unit> {
            val file = File(folder, "failing.mp4")
            val timeline = TestFilms.timeline(List(8) { 20 to 12 }, failAt = 5)

            try {
                FilmEncoder().encode(timeline, file)
                fail("the film was made")
            } catch (error: IllegalStateException) {
                assertEquals("photo 5 can't be read", error.message)
            }
            assertFalse(file.exists())
        }

    @Test
    fun givenAFilmBeingWritten_whenCancelled_thenItStopsAndLeavesNoFile() =
        runBlocking<Unit> {
            val file = File(folder, "cancelled.mp4")
            val timeline = TestFilms.timeline(List(10) { 60 to 12 })
            val reached = CompletableDeferred<Unit>()

            val writing =
                async(Dispatchers.Default) {
                    FilmEncoder().encode(timeline, file) {
                        if (it * (timeline.frameCount + 1) >=
                            100
                        ) {
                            reached.complete(Unit)
                        }
                    }
                }
            reached.await()
            writing.cancel()
            try {
                writing.await()
                fail("the film was made")
            } catch (_: CancellationException) {
            }
            assertFalse(file.exists())
        }

    @Test
    fun givenACardThatCantBeDrawn_whenWriting_thenItFailsWithThatErrorAndLeavesNoFile() =
        runBlocking<Unit> {
            val file = File(folder, "failing-card.mp4")
            val timeline = TestFilms.timeline(List(8) { 20 to 12 }, failCardAt = 3)

            try {
                FilmEncoder().encode(timeline, file)
                fail("the film was made")
            } catch (error: IllegalStateException) {
                assertEquals("card 3 can't be drawn", error.message)
            }
            assertFalse(file.exists())
        }

    /**
     * The Swift core's `FilmPictureTests` of colour: a mid-grey plays back mid-grey, red and blue as themselves, a
     * cross-fade between them in between, and a card over its picture.
     */
    @Test
    fun givenGreyRedBlueAndACardOverGreen_whenWrittenAndReadBack_thenEachPlaysBackAsItsOwnColour() =
        runBlocking<Unit> {
            val spec = FilmSpec.VERTICAL
            val centre = spec.width / 2 to spec.height / 2
            val below = spec.width / 2 to spec.height * 3 / 4
            val card = {
                Bitmap.createBitmap(spec.width, spec.height, Bitmap.Config.ARGB_8888).also {
                    Canvas(it).drawRect(
                        spec.width / 2 - 100f,
                        spec.height / 2 - 100f,
                        spec.width / 2 + 100f,
                        spec.height / 2 + 100f,
                        Paint().apply { color = Color.WHITE },
                    )
                }
            }
            val timeline =
                FilmTimeline(
                    spec,
                    listOf(
                        FilmClip(30, FilmPicture.Solid(FilmColor(0.5, 0.5, 0.5))),
                        FilmClip(30, FilmPicture.Solid(FilmColor(1.0, 0.0, 0.0))),
                        FilmClip(
                            30,
                            FilmPicture.Solid(FilmColor(0.0, 0.0, 1.0)),
                            transitionIn = FilmTransition.Crossfade(12),
                        ),
                        FilmClip(30, FilmPicture.Solid(FilmColor(0.0, 1.0, 0.0)), overlay = card),
                    ),
                )
            val file = File(folder, "colours.mp4")

            FilmEncoder(TestFilms.marker).encode(timeline, file)
            val film = TestFilms.readBack(file, listOf(centre, below))

            fun at(frame: Int) = film.colours[film.numbers.indexOf(frame)]

            val grey = at(15)[0]
            val red = at(45)[0]
            val blue = at(85)[0]
            val middle = at(65)[0]
            // sRGB 0.5 is 128 of 255: Y 126 in limited range, and no colour.
            assertEquals(126.0, grey.y.toDouble(), 6.0)
            assertEquals(128.0, grey.cb.toDouble(), 4.0)
            assertEquals(128.0, grey.cr.toDouble(), 4.0)
            // BT.709: red is Y 63, Cr 240; blue is Y 32, Cb 240. Tagged BT.601 instead, red would be Y 81.
            assertEquals(63.0, red.y.toDouble(), 8.0)
            assertTrue("red $red", red.cr > 220 && red.cb < 128)
            assertEquals(32.0, blue.y.toDouble(), 8.0)
            assertTrue("blue $blue", blue.cb > 220 && blue.cr < 140)
            // Six of the fade's thirteen steps in: between the two, on every channel.
            assertTrue(
                "middle $middle",
                middle.y in blue.y..red.y && middle.cb in red.cb..blue.cb && middle.cr in blue.cr..red.cr,
            )
            // The card is white over the green it covers only where it is drawn.
            val (over, beside) = at(105)
            assertTrue("card $over", over.y > 225)
            assertEquals(173.0, beside.y.toDouble(), 8.0)
            file.delete()
        }

    private companion object {
        /** The MP4 file keeps times in its own units: a frame is never further than this from its number's time. */
        const val TICK_US = 1_000L
    }
}

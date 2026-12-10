package app.dadsaga.filmkit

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
    fun everyFrameIsWrittenOnceInOrderAtItsNumbersTime() =
        runBlocking<Unit> {
            val (name, clips) = TestFilms.longestGoldenFilm()
            val timeline = TestFilms.timeline(clips)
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
            file.delete()
        }

    @Test
    fun aPhotoThatCantBeReadFailsTheFilmAndLeavesNoFile() =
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
    fun aCancelledFilmStopsAndLeavesNoFile() =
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

    private companion object {
        /** The MP4 file keeps times in its own units: a frame is never further than this from its number's time. */
        const val TICK_US = 1_000L
    }
}

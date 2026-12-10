package app.dadsaga.filmkit

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.coroutines.EmptyCoroutineContext

/**
 * The film's frames in order: what the Swift core's `FilmLoadingTests` and `FilmFailureTests` check of `VideoTrack`,
 * with doubles for the images and the drawing.
 */
class FilmTrackTests {
    private val black = FilmPicture.Solid(FilmColor.BLACK)

    private class Shot(
        val clip: Int,
        val live: MutableSet<Int>,
    ) : FilmShot {
        var recycled = false

        override fun recycle() {
            recycled = true
            live -= clip
        }
    }

    private class Source(
        clips: List<FilmClip>,
        val failAt: Int? = null,
    ) : ShotSource<Shot> {
        private val index = clips.withIndex().associate { it.value to it.index }
        val live = mutableSetOf<Int>()
        val loaded = mutableListOf<Shot>()
        var mostLive = 0

        override suspend fun load(clip: FilmClip): Shot {
            val number = index.getValue(clip)
            if (number == failAt) throw IllegalStateException("clip $number")
            live += number
            mostLive = maxOf(mostLive, live.size)
            return Shot(number, live).also { loaded += it }
        }
    }

    /** Each frame drawn, as "number:clip/local" with "<clip/local@progress" for a fade. */
    private class Sink : FrameSink<Shot> {
        val frames = mutableListOf<String>()

        override suspend fun draw(
            number: Int,
            shot: Shot,
            local: Int,
            fade: Fade<Shot>?,
        ) {
            check(!shot.recycled && fade?.from?.recycled != true) { "drawn after it was let go" }
            // The encoder's sink waits for each frame's turn.
            yield()
            frames +=
                "$number:${shot.clip}/$local" +
                (fade?.let { " <${it.from.clip}/${it.local}@${"%.2f".format(it.progress)}" } ?: "")
        }
    }

    private fun clips(vararg frames: Pair<Int, Int>) =
        frames.map { (length, fade) -> FilmClip(length, black, transitionIn = FilmTransition.Crossfade(fade)) }

    @Test
    fun `given clips that fade in, when written, then each fades from the last frame before it and ends as itself`() =
        runTest {
            val clips = clips(3 to 2, 4 to 2, 2 to 5)
            val sink = Sink()

            FilmTrack(FilmTimeline(FilmSpec.VERTICAL, clips), Source(clips), sink, EmptyCoroutineContext).write {}

            assertEquals(
                listOf(
                    // The first clip has nothing to fade from.
                    "0:0/0",
                    "1:0/1",
                    "2:0/2",
                    "3:1/0 <0/2@0.33",
                    "4:1/1 <0/2@0.67",
                    "5:1/2",
                    "6:1/3",
                    // A fade longer than its clip is cut short.
                    "7:2/0 <1/3@0.50",
                    "8:2/1",
                ),
                sink.frames,
            )
        }

    @Test
    fun `given many fading clips, when written, then each loads before it is needed and two at most are in memory`() =
        runTest {
            val clips = List(12) { FilmClip(5, black, transitionIn = FilmTransition.Crossfade(3)) }
            val source = Source(clips)
            val written = mutableListOf<Int>()

            FilmTrack(FilmTimeline(FilmSpec.VERTICAL, clips), source, Sink(), EmptyCoroutineContext).write {
                written +=
                    it
            }

            assertEquals((0 until 12).toList(), source.loaded.map { it.clip })
            assertEquals(2, source.mostLive)
            assertTrue(source.loaded.all { it.recycled })
            assertEquals((1..60).toList(), written)
        }

    @Test
    fun `given a clip that fails to load, when written, then it fails with that error and lets every image go`() =
        runTest {
            val clips = clips(5 to 0, 5 to 2, 5 to 2)
            val source = Source(clips, failAt = 2)

            val error =
                assertThrows(IllegalStateException::class.java) {
                    kotlinx.coroutines.runBlocking {
                        FilmTrack(
                            FilmTimeline(FilmSpec.VERTICAL, clips),
                            source,
                            Sink(),
                            EmptyCoroutineContext,
                        ).write {}
                    }
                }

            assertEquals("clip 2", error.message)
            assertTrue(source.loaded.all { it.recycled })
            assertEquals(emptySet<Int>(), source.live)
        }

    @Test
    fun `given a film being written, when cancelled, then it stops before the next frame and lets every image go`() =
        runTest {
            val clips = clips(50 to 0, 50 to 12)
            val source = Source(clips)
            val reached = CompletableDeferred<Unit>()
            val sink = Sink()
            val writing =
                async {
                    FilmTrack(FilmTimeline(FilmSpec.VERTICAL, clips), source, sink, EmptyCoroutineContext).write {
                        if (it == 10) reached.complete(Unit)
                    }
                }
            reached.await()
            writing.cancelAndJoin()

            assertTrue(writing.isCancelled)
            assertTrue(sink.frames.size < 100)
            assertTrue(source.loaded.all { it.recycled })
        }

    @Test
    fun `given a photo still loading, when the film is cancelled and the load ends after, then its shot is let go`() =
        runTest {
            val clips = clips(20 to 0, 20 to 12)
            val loaded = CompletableDeferred<Unit>()
            val shots = mutableListOf<Shot>()
            val live = mutableSetOf<Int>()
            // The second clip's photo takes its time and doesn't stop when asked, as a decode in progress doesn't.
            val source =
                ShotSource { clip ->
                    val number = clips.indexOf(clip)
                    if (number == 1) withContext(NonCancellable) { loaded.await() }
                    live += number
                    Shot(number, live).also { shots += it }
                }
            val reached = CompletableDeferred<Unit>()
            val writing =
                async {
                    FilmTrack(FilmTimeline(FilmSpec.VERTICAL, clips), source, Sink(), EmptyCoroutineContext).write {
                        if (it == 3) reached.complete(Unit)
                    }
                }
            reached.await()
            writing.cancel()
            loaded.complete(Unit)
            writing.join()

            assertEquals(listOf(0, 1), shots.map { it.clip })
            assertTrue(shots.all { it.recycled })
        }
}

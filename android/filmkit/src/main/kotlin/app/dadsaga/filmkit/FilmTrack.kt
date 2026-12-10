package app.dadsaga.filmkit

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext

/** A clip with its images loaded, ready to draw; its images are let go with [recycle]. */
internal interface FilmShot {
    fun recycle()
}

/** Loads a clip's images. */
internal fun interface ShotSource<S : FilmShot> {
    suspend fun load(clip: FilmClip): S
}

/** An earlier shot a clip's first frames dissolve in from: its frame [local], and how far the dissolve has come. */
internal class Fade<S : FilmShot>(
    val from: S,
    val local: Int,
    val progress: Double,
)

/** Draws the film's frames, one after another. */
internal interface FrameSink<S : FilmShot> {
    /** Frame [number] of the film: frame [local] of [shot]'s clip, dissolving in from [fade] if there is one. */
    suspend fun draw(
        number: Int,
        shot: S,
        local: Int,
        fade: Fade<S>?,
    )
}

/**
 * The film's pictures, frame by frame: the Swift core's `VideoTrack` (ADR-0036 §3).
 *
 * A clip's images load once the clip before it has finished fading in, on [loading], and are let go when the clip
 * after it has faded in from them: at most two clips' images are in memory at once. A clip that fades in does so from
 * the previous clip's last frame, drawn again from its shot. Cancelling stops it before the next frame; whatever ends
 * it, every shot it loaded is let go.
 */
internal class FilmTrack<S : FilmShot>(
    private val timeline: FilmTimeline,
    private val source: ShotSource<S>,
    private val sink: FrameSink<S>,
    private val loading: CoroutineContext,
) {
    /** @param written called after each frame with the number of frames drawn so far. */
    suspend fun write(written: (Int) -> Unit) =
        coroutineScope {
            val clips = timeline.clips
            val shots = Shots(this)
            try {
                var current = shots.load(clips.first())
                var previous: S? = null
                var previousFrames = 0
                var number = 0
                for ((index, clip) in clips.withIndex()) {
                    val fadeFrames = if (previous == null) 0 else clip.fadeFrames
                    for (local in 0 until clip.frames) {
                        ensureActive()
                        if (local == fadeFrames) {
                            shots.letGo(previous)
                            previous = null
                            shots.loadAhead(clips.getOrNull(index + 1))
                        }
                        val fade = previous?.let { Fade(it, previousFrames - 1, (local + 1.0) / (fadeFrames + 1)) }
                        sink.draw(number, current, local, fade)
                        written(++number)
                    }
                    previous = current
                    previousFrames = clip.frames
                    current = shots.next() ?: current
                }
            } finally {
                withContext(NonCancellable) { shots.letGoOfAll() }
            }
        }

    /**
     * The shots loaded and not yet let go, and the one loading ahead. A shot counts as loaded the moment its source
     * returns it, on whatever thread, so one that arrives after the film was cancelled is let go too.
     */
    private inner class Shots(
        private val scope: CoroutineScope,
    ) {
        private val live = ConcurrentLinkedQueue<S>()
        private var upcoming: Deferred<S>? = null

        suspend fun load(clip: FilmClip): S = withContext(loading) { source.load(clip).also(live::add) }

        fun loadAhead(clip: FilmClip?) {
            upcoming = clip?.let { scope.async(loading) { source.load(it).also(live::add) } }
        }

        /** The shot loading ahead, once it has loaded; `null` if none is. */
        suspend fun next(): S? {
            val next = upcoming ?: return null
            // Kept until it has loaded, so a cancel meanwhile still waits for it and lets its shot go.
            return next.await().also { upcoming = null }
        }

        fun letGo(shot: S?) {
            if (shot != null && live.remove(shot)) shot.recycle()
        }

        /** Waits for a load still running to end, then lets every shot go. */
        suspend fun letGoOfAll() {
            upcoming?.cancelAndJoin()
            upcoming = null
            live.toList().forEach(::letGo)
        }
    }
}

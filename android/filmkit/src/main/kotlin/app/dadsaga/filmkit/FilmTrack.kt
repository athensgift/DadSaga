package app.dadsaga.filmkit

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/** A clip with its images loaded, ready to draw; its images are let go with [recycle]. */
internal interface FilmShot {
    fun recycle()
}

/** Loads a clip's images. */
internal fun interface ShotSource<S : FilmShot> {
    suspend fun load(clip: FilmClip): S
}

/** An earlier shot that a clip's first frames dissolve in from: its frame [local], and how far the dissolve has come. */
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
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun write(written: (Int) -> Unit) =
        coroutineScope {
            val clips = timeline.clips
            val live = mutableListOf<S>()
            var upcoming: Deferred<S>? = null

            fun load(clip: FilmClip) = async(loading) { source.load(clip) }

            fun letGo(shot: S?) {
                if (shot != null && live.remove(shot)) shot.recycle()
            }
            try {
                var current = withContext(loading) { source.load(clips.first()) }.also { live += it }
                var previous: S? = null
                var previousFrames = 0
                var number = 0
                for ((index, clip) in clips.withIndex()) {
                    val fadeFrames = if (previous == null) 0 else clip.fadeFrames
                    for (local in 0 until clip.frames) {
                        ensureActive()
                        if (local == fadeFrames) {
                            letGo(previous)
                            previous = null
                            clips.getOrNull(index + 1)?.let { upcoming = load(it) }
                        }
                        val fade = previous?.let { Fade(it, previousFrames - 1, (local + 1.0) / (fadeFrames + 1)) }
                        sink.draw(number, current, local, fade)
                        number++
                        written(number)
                    }
                    previous = current
                    previousFrames = clip.frames
                    upcoming?.let { next ->
                        upcoming = null
                        current = next.await().also { live += it }
                    }
                }
                letGo(previous)
            } finally {
                upcoming?.let { next ->
                    when {
                        !next.isCompleted -> next.cancel()
                        next.getCompletionExceptionOrNull() == null -> next.getCompleted().recycle()
                    }
                }
                live.toList().forEach(::letGo)
            }
        }
}

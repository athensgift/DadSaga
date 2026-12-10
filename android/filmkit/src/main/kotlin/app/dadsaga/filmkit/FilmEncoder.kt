package app.dadsaga.filmkit

import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.cancellation.CancellationException

/**
 * Writes a [FilmTimeline] to an MP4 file (ADR-0036 §3, ADR-0118, ADR-0119): each frame drawn on the encoder's input
 * surface by the GPU, one clip's images loading while the one before is written, and the music decoded, faded and
 * encoded beside the pictures, which are paced and leave the processor free for it.
 *
 * Cancelling the calling coroutine stops it before the next frame, deletes the file and rethrows the cancellation; any
 * failure deletes the file too, and comes back as it was: a loader's own error, or the writer's or the music's as a
 * [FilmError]. Music that can't be opened fails before the first picture. A film whose encoder gave a picture too few
 * or too many fails with [FilmError.FramesLost]: a film is whole, or there is none.
 */
class FilmEncoder internal constructor(
    private val hook: FilmFrameHook?,
) {
    constructor() : this(null)

    /** How many frames the renderer reported dropped and drew again, in the last film. For the measurements. */
    internal var redrawn = 0
        private set

    /**
     * Anything already at [output] is deleted first, once the timeline has passed its checks.
     *
     * @param progress called on the drawing thread after each frame with a rising value below 1, and with 1 once the
     *   file is complete. A film that fails or is cancelled never reaches 1.
     */
    suspend fun encode(
        timeline: FilmTimeline,
        output: File,
        progress: (Double) -> Unit = {},
    ) {
        timeline.validate()
        output.delete()
        // The renderer is driven from one thread, as a window's is; the images load elsewhere meanwhile.
        val drawing = Executors.newSingleThreadExecutor { Thread(it, "film-draw") }.asCoroutineDispatcher()
        var whole = false
        try {
            withContext(drawing) { write(timeline, output, progress) }
            whole = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (
            @Suppress("TooGenericExceptionCaught") error: Exception,
        ) {
            // The writer's own failures are already `FilmError`s; a loader's comes back as it was thrown.
            throw if (isFull(output.parentFile)) FilmError.NotEnoughSpace(error) else error
        } finally {
            drawing.close()
            // Whatever ended it early, an error of any kind or a cancel, leaves no film.
            if (!whole) output.delete()
        }
        progress(1.0)
    }

    private suspend fun write(
        timeline: FilmTimeline,
        output: File,
        progress: (Double) -> Unit,
    ) {
        val spec = timeline.spec
        val frameCount = timeline.frameCount
        var music: DecodedMusic? = null
        var gate: MuxerGate<MediaFormat>? = null
        var session: EncoderSession? = null
        var sound: AacEncoderSession? = null
        var sink: HardwareFrameSink? = null
        try {
            val source = timeline.music?.let { DecodedMusic.open(it.source) }.also { music = it }
            val muxer = MuxerGate(openMuxer(output), if (source == null) 1 else 2).also { gate = it }
            val encoder = EncoderSession.start(spec, muxer).also { session = it }
            val pictures = MutableStateFlow(0L)
            val bed =
                source?.let {
                    val aac = AacEncoderSession.start(spec, muxer).also { sound = it }
                    MusicBed(it, aac, spec.audioSampleRate, timeline.music?.fadeOutSeconds ?: 0.0, pictures)
                }
            val frames = HardwareFrameSink(spec, encoder.surface, frameCount, hook).also { sink = it }
            // Either track's failure stops the other, and is what comes back.
            coroutineScope {
                val samples = AudioTiming.samples(frameCount, spec.framesPerSecond, spec.audioSampleRate)
                val playing = bed?.let { async(Dispatchers.IO) { it.write(samples) } }
                FilmTrack(timeline, BitmapShotSource(spec), frames, Dispatchers.Default).write { written ->
                    encoder.checkWriting()
                    pictures.value = presentationMicros(written, spec.framesPerSecond)
                    // Finishing the file is the last step, so the last frame stops short of 1.
                    progress(written / (frameCount + 1.0))
                }
                pictures.value = MusicBed.PICTURES_DONE
                playing?.await()
            }
            redrawn = frames.redrawn
            val written = encoder.finish()
            if (written != frameCount) throw FilmError.FramesLost(frameCount, written)
            muxer.stop()
        } finally {
            withContext(NonCancellable) {
                // The renderer first, then the encoders, then the muxer they wrote to; each whatever the last did.
                runCatching { sink?.close() }
                runCatching { session?.release() }
                runCatching { sound?.close() }
                runCatching { music?.close() }
                gate?.release()
            }
        }
    }

    private fun openMuxer(output: File): SampleMuxer<MediaFormat> =
        try {
            Mp4SampleMuxer(output)
        } catch (
            @Suppress("TooGenericExceptionCaught") error: Exception,
        ) {
            throw FilmError.WriterFailed("the file couldn't be opened", error)
        }

    internal companion object {
        /** Less room than this left beside a film that failed: the disk filled up. */
        private const val FULL_DISK_BYTES = 16L * 1024 * 1024

        /** Whether [folder], where a film failed, has too little room left: a folder that isn't there isn't full. */
        fun isFull(folder: File?): Boolean = folder?.isDirectory == true && folder.usableSpace < FULL_DISK_BYTES
    }
}

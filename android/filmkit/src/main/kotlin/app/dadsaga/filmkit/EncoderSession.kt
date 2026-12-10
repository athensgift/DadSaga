package app.dadsaga.filmkit

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.io.File

/**
 * One H.264 encoder fed through its input surface, and the muxer that writes what it gives to an MP4 file: each
 * picture under its number's time, never the clock's the surface stamped it with (ADR-0118 §3). The encoder's output
 * is drained on a thread of its own, which does nothing else, so the encoder is never kept waiting.
 */
internal class EncoderSession private constructor(
    private val spec: FilmSpec,
    private val codec: MediaCodec,
    private val muxer: MediaMuxer,
    private val drain: HandlerThread,
    highProfile: Boolean,
) {
    val surface: Surface
    private val ended = CompletableDeferred<Int>()
    private var track = -1
    private var written = 0

    @Volatile private var muxing = false

    init {
        codec.setCallback(Drain(), Handler(drain.looper))
        codec.configure(format(spec, highProfile), null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        surface = codec.createInputSurface()
        codec.start()
    }

    /**
     * Throws the encoder's or the muxer's failure if one has happened: checked after every frame, so a film whose
     * writing failed stops at once, instead of drawing to its end into an encoder that no longer takes pictures.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun checkWriting() {
        if (ended.isCompleted) ended.getCompletionExceptionOrNull()?.let { throw it }
    }

    /** Every frame has been drawn and presented: the encoder may finish. Returns how many pictures it gave. */
    suspend fun finish(): Int {
        wrapped("ending the encoder's input") { codec.signalEndOfInputStream() }
        val count = ended.await()
        wrapped("finishing the file") { muxer.stop() }
        muxing = false
        return count
    }

    private inline fun wrapped(
        step: String,
        block: () -> Unit,
    ) = try {
        block()
    } catch (
        @Suppress("TooGenericExceptionCaught") error: RuntimeException,
    ) {
        throw FilmError.WriterFailed("$step failed", error)
    }

    /**
     * Lets everything go; the file stays as it is. Safe after a failure, and to call twice. The encoder is stopped and
     * its drain thread finished before the encoder and the muxer are freed, so no callback is still writing a buffer
     * the encoder has let go.
     */
    fun release() {
        runCatching { codec.stop() }
        drain.quitSafely()
        drain.join()
        runCatching { codec.release() }
        runCatching { surface.release() }
        if (muxing) runCatching { muxer.stop() }
        runCatching { muxer.release() }
    }

    private inner class Drain : MediaCodec.Callback() {
        override fun onInputBufferAvailable(
            codec: MediaCodec,
            index: Int,
        ) = Unit

        override fun onOutputFormatChanged(
            codec: MediaCodec,
            format: MediaFormat,
        ) {
            try {
                track = muxer.addTrack(format)
                muxer.start()
                muxing = true
            } catch (
                @Suppress("TooGenericExceptionCaught") error: RuntimeException,
            ) {
                ended.completeExceptionally(FilmError.WriterFailed("the film's format was refused", error))
            }
        }

        override fun onOutputBufferAvailable(
            codec: MediaCodec,
            index: Int,
            info: MediaCodec.BufferInfo,
        ) {
            try {
                val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (info.size > 0 && !isConfig) {
                    info.presentationTimeUs = presentationMicros(written, spec.framesPerSecond)
                    muxer.writeSampleData(track, checkNotNull(codec.getOutputBuffer(index)), info)
                    written++
                }
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) ended.complete(written)
            } catch (
                @Suppress("TooGenericExceptionCaught") error: RuntimeException,
            ) {
                ended.completeExceptionally(FilmError.WriterFailed("writing the film failed", error))
            } finally {
                // Given back whatever happened, so the encoder never runs out of buffers and backs up into the
                // renderer, whose thread the app's windows share.
                runCatching { codec.releaseOutputBuffer(index, false) }
            }
        }

        override fun onError(
            codec: MediaCodec,
            error: MediaCodec.CodecException,
        ) {
            ended.completeExceptionally(FilmError.WriterFailed("the encoder failed", error))
        }
    }

    companion object {
        private const val KEY_FRAME_SECONDS = 2

        /** An encoder for [spec], writing to [output]; what fails to start is a [FilmError]. */
        fun start(
            spec: FilmSpec,
            output: File,
        ): EncoderSession =
            try {
                open(spec, output)
            } catch (error: FilmError) {
                throw error
            } catch (
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                throw FilmError.WriterFailed("the encoder couldn't start", error)
            }

        private fun open(
            spec: FilmSpec,
            output: File,
        ): EncoderSession {
            val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            val (name, highProfile) =
                listOf(true, false).firstNotNullOfOrNull { profile ->
                    codecs.findEncoderForFormat(lookup(spec, profile))?.let { it to profile }
                } ?: throw FilmError.EncoderUnavailable()
            val codec = MediaCodec.createByCodecName(name)
            val muxer =
                runCatching { MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) }
                    .onFailure { codec.release() }
                    .getOrThrow()
            val drain = HandlerThread("film-drain").apply { start() }
            return runCatching { EncoderSession(spec, codec, muxer, drain, highProfile) }
                .onFailure {
                    codec.release()
                    muxer.release()
                    drain.quitSafely()
                }.getOrThrow()
        }

        /** What an encoder must take: H.264 from a surface, High profile if [profile]; no frame rate, for lookups. */
        private fun lookup(
            spec: FilmSpec,
            profile: Boolean,
        ) = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, spec.width, spec.height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, spec.videoBitRate)
            if (profile) {
                setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileHigh)
                setInteger(MediaFormat.KEY_LEVEL, MediaCodecInfo.CodecProfileLevel.AVCLevel41)
            }
        }

        /** The film's format: BT.709 limited, as iOS tags its films; a key frame every two seconds; no B-frames. */
        private fun format(
            spec: FilmSpec,
            profile: Boolean,
        ) = lookup(spec, profile).apply {
            setInteger(MediaFormat.KEY_FRAME_RATE, spec.framesPerSecond)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, KEY_FRAME_SECONDS)
            setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
            setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709)
            setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
            setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
            setInteger(MediaFormat.KEY_PRIORITY, 1)
        }
    }
}

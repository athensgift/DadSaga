package app.dadsaga.filmkit

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.Closeable
import java.nio.ByteOrder
import kotlin.coroutines.cancellation.CancellationException

/**
 * The film's sound encoded as stereo AAC-LC and given to the muxer's gate (ADR-0119 §3): one encoder in synchronous
 * mode, fed and drained by the one coroutine that writes the sound, each block under its first sample's time. It
 * stops between two waits when that coroutine is cancelled. The writer's failures are [FilmError.WriterFailed].
 */
internal class AacEncoderSession private constructor(
    private val sampleRate: Int,
    private val encoder: MediaCodec,
    private val gate: MuxerGate<MediaFormat>,
) : PcmSink,
    Closeable {
    private val info = MediaCodec.BufferInfo()
    private var track = -1
    private var lastMicros = -1L
    private var ended = false

    override suspend fun write(
        pcm: ShortArray,
        frames: Int,
        first: Long,
        last: Boolean,
    ) {
        val context = currentCoroutineContext()
        val samples = frames * FILM_CHANNELS
        var given = 0
        var idle = 0
        try {
            do {
                context.ensureActive()
                val taken = give(pcm, given, samples, first, last)
                given += taken
                var passed = false
                while (take(0)) passed = true
                idle = stalled(idle, moved = taken > 0 || passed)
            } while (given < samples)
            while (last && !ended) {
                context.ensureActive()
                idle = stalled(idle, moved = take(TIMEOUT_US))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (
            @Suppress("TooGenericExceptionCaught") error: RuntimeException,
        ) {
            throw FilmError.WriterFailed("writing the film's sound failed", error)
        }
    }

    /** The waits in a row that moved nothing: an encoder that takes and gives nothing for this long never will. */
    private fun stalled(
        idle: Int,
        moved: Boolean,
    ): Int {
        if (moved) return 0
        if (idle >= IDLE_LIMIT) throw FilmError.WriterFailed("the sound's encoder stopped")
        return idle + 1
    }

    /** Gives the encoder as many of [pcm]'s samples from [from] as its next buffer holds; how many it took. */
    private fun give(
        pcm: ShortArray,
        from: Int,
        samples: Int,
        first: Long,
        last: Boolean,
    ): Int {
        val input = encoder.dequeueInputBuffer(TIMEOUT_US)
        if (input < 0) return 0
        val buffer = checkNotNull(encoder.getInputBuffer(input))
        buffer.clear()
        val count = minOf(samples - from, buffer.remaining() / BYTES / FILM_CHANNELS * FILM_CHANNELS)
        buffer.order(ByteOrder.nativeOrder()).asShortBuffer().put(pcm, from, count)
        val micros = AudioTiming.micros(first + from / FILM_CHANNELS, sampleRate)
        val flags = if (last && from + count == samples) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
        encoder.queueInputBuffer(input, 0, count * BYTES, micros, flags)
        return count
    }

    /** Passes the encoder's next output on, waiting up to [timeoutMicros] for it; false if there was none. */
    private fun take(timeoutMicros: Long): Boolean {
        val output = encoder.dequeueOutputBuffer(info, timeoutMicros)
        if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) track = gate.addTrack(encoder.outputFormat)
        if (output < 0) return output != MediaCodec.INFO_TRY_AGAIN_LATER
        try {
            if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                val buffer = checkNotNull(encoder.getOutputBuffer(output))
                buffer.position(info.offset).limit(info.offset + info.size)
                // A muxer refuses a track whose times don't rise.
                lastMicros = maxOf(info.presentationTimeUs, lastMicros + 1)
                gate.write(track, buffer, lastMicros, info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM.inv())
            }
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) ended = true
        } finally {
            encoder.releaseOutputBuffer(output, false)
        }
        return true
    }

    override fun close() {
        runCatching { encoder.stop() }
        runCatching { encoder.release() }
    }

    companion object {
        private const val TIMEOUT_US = 10_000L
        private const val BYTES = 2
        private const val IDLE_LIMIT = 500
        private const val INPUT_BYTES = 16_384

        /** An AAC encoder for [spec]'s sound, writing through [gate]; a phone without one is a [FilmError]. */
        fun start(
            spec: FilmSpec,
            gate: MuxerGate<MediaFormat>,
        ): AacEncoderSession {
            val format =
                MediaFormat
                    .createAudioFormat(
                        MediaFormat.MIMETYPE_AUDIO_AAC,
                        spec.audioSampleRate,
                        FILM_CHANNELS,
                    ).apply {
                        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                        setInteger(MediaFormat.KEY_BIT_RATE, spec.audioBitRate)
                        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, INPUT_BYTES)
                    }
            var encoder: MediaCodec? = null
            try {
                encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                encoder.start()
                return AacEncoderSession(spec.audioSampleRate, encoder, gate)
            } catch (
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                runCatching { encoder?.release() }
                throw FilmError.AudioEncoderUnavailable(error)
            }
        }
    }
}

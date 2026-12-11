package app.dadsaga.filmkit

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * A [MusicSource]'s first audio track, decoded block by block (ADR-0119 §3): `MediaExtractor` reads the file and a
 * decoder in synchronous mode gives its sound. Used by one thread at a time. Everything that goes wrong while reading
 * is a [FilmError.MusicUnreadable].
 */
internal class DecodedMusic private constructor(
    private val extractor: MediaExtractor,
    private val decoder: MediaCodec,
    override val declaredMicros: Long?,
) : PcmSource,
    Closeable {
    private val info = MediaCodec.BufferInfo()
    private var inputDone = false
    private var outputDone = false
    private var float = false

    // The first block is decoded when the music opens, to learn what the decoder really gives.
    private var first: ShortArray? = null

    override var sampleRate = 0
        private set
    override var channels = 0
        private set

    override fun read(): ShortArray? = first?.also { first = null } ?: unreadable { decode() }

    override fun rewind() =
        unreadable {
            extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            decoder.flush()
            inputDone = false
            outputDone = false
        }

    override fun close() {
        runCatching { decoder.stop() }
        runCatching { decoder.release() }
        runCatching { extractor.release() }
    }

    private fun decode(): ShortArray? {
        var idle = 0
        while (!outputDone) {
            if (!inputDone) feed()
            val output = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
            if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) learn(decoder.outputFormat)
            if (output < 0) {
                // A decoder that gives nothing for this long never will.
                if (++idle > IDLE_LIMIT) throw FilmError.MusicUnreadable()
                continue
            }
            val block = samples(checkNotNull(decoder.getOutputBuffer(output)))
            outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            decoder.releaseOutputBuffer(output, false)
            if (block.isNotEmpty()) return block
        }
        return null
    }

    /** Gives the decoder the file's next sample, if it has room, or the file's end. */
    private fun feed() {
        val input = decoder.dequeueInputBuffer(TIMEOUT_US)
        if (input < 0) return
        val size = extractor.readSampleData(checkNotNull(decoder.getInputBuffer(input)), 0)
        if (size < 0) {
            decoder.queueInputBuffer(input, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            inputDone = true
        } else {
            decoder.queueInputBuffer(input, 0, size, extractor.sampleTime, 0)
            extractor.advance()
        }
    }

    private fun learn(format: MediaFormat) {
        val known = sampleRate to channels
        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        // Music that changes its rate or channels on the way would play at the wrong pitch from there.
        if (known != 0 to 0 && known != sampleRate to channels) throw FilmError.MusicUnreadable()
        val encoding =
            if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }
        float = encoding == AudioFormat.ENCODING_PCM_FLOAT
        val read = float || encoding == AudioFormat.ENCODING_PCM_16BIT
        if (!read || sampleRate <= 0 || channels !in 1..FILM_CHANNELS) throw FilmError.MusicUnreadable()
    }

    /** The decoder's output as 16-bit samples, whole frames only. */
    private fun samples(buffer: ByteBuffer): ShortArray {
        if (info.size == 0) return ShortArray(0)
        if (channels == 0) throw FilmError.MusicUnreadable()
        buffer.position(info.offset).limit(info.offset + info.size)
        buffer.order(ByteOrder.nativeOrder())
        return if (float) {
            val floats = buffer.asFloatBuffer()
            ShortArray(floats.remaining() / channels * channels) {
                val sample = (floats.get(it) * Short.MAX_VALUE).roundToInt()
                sample.coerceIn(-Short.MAX_VALUE, Short.MAX_VALUE.toInt()).toShort()
            }
        } else {
            val shorts = buffer.asShortBuffer()
            ShortArray(shorts.remaining() / channels * channels).also { shorts.get(it) }
        }
    }

    private inline fun <T> unreadable(block: () -> T): T =
        try {
            block()
        } catch (error: FilmError) {
            throw error
        } catch (
            @Suppress("TooGenericExceptionCaught") error: Exception,
        ) {
            throw FilmError.MusicUnreadable(error)
        }

    companion object {
        private const val TIMEOUT_US = 10_000L
        private const val IDLE_LIMIT = 500

        /**
         * Opens [music] and decodes its first block: music with no sound, under half a second by its own word, or
         * that can't be decoded at all fails here, before the film's first picture.
         */
        fun open(music: MusicSource): DecodedMusic {
            val extractor = MediaExtractor()
            var decoder: MediaCodec? = null
            try {
                music.open().use { extractor.setDataSource(it) }
                val track = extractor.audioTrack()
                val format = extractor.getTrackFormat(track)
                val timed = format.containsKey(MediaFormat.KEY_DURATION)
                val declared = if (timed) format.getLong(MediaFormat.KEY_DURATION) else null
                if (declared != null && declared < MusicBed.SHORTEST_LOOP_MICROS) throw FilmError.MusicTooShort()
                extractor.selectTrack(track)
                decoder = MediaCodec.createDecoderByType(extractor.mime(track))
                decoder.configure(format, null, null, 0)
                decoder.start()
                return DecodedMusic(extractor, decoder, declared).apply { first = checkNotNull(decode()) }
            } catch (
                @Suppress("TooGenericExceptionCaught") error: Exception,
            ) {
                runCatching { decoder?.release() }
                runCatching { extractor.release() }
                throw error as? FilmError ?: FilmError.MusicUnreadable(error)
            }
        }

        private fun MediaExtractor.audioTrack(): Int =
            (0 until trackCount).firstOrNull { mime(it).startsWith("audio/") } ?: throw FilmError.MusicHasNoAudio()

        private fun MediaExtractor.mime(track: Int): String =
            getTrackFormat(track).getString(MediaFormat.KEY_MIME).orEmpty()
    }
}

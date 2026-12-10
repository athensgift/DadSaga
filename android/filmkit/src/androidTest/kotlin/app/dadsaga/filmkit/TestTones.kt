package app.dadsaga.filmkit

import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Music for the writer's tests on a device, made in the test, and the means to hear a film's sound again. */
internal object TestTones {
    /** Half of full scale: a sine of it has an RMS of 0.35. */
    const val AMPLITUDE = 0.5

    /** A sine of [hz], the same in every channel, as a 16-bit WAV file. */
    fun wav(
        file: File,
        seconds: Double,
        hz: Double,
        rate: Int = 48_000,
        channels: Int = 2,
    ): File {
        val pcm = tone(seconds, hz, rate, channels)
        val header = ByteBuffer.allocate(WAV_HEADER).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(WAV_HEADER - 8 + pcm.size * 2).put("WAVEfmt ".toByteArray())
        header
            .putInt(16)
            .putShort(1)
            .putShort(channels.toShort())
            .putInt(rate)
            .putInt(rate * channels * 2)
        header
            .putShort((channels * 2).toShort())
            .putShort(16)
            .put("data".toByteArray())
            .putInt(pcm.size * 2)
        val body = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        body.asShortBuffer().put(pcm)
        file.outputStream().use {
            it.write(header.array())
            it.write(body.array())
        }
        return file
    }

    /** A stereo sine of [hz] as AAC in an MP4 file, as the bundled tracks are: through the film's own AAC writer. */
    fun m4a(
        file: File,
        seconds: Double,
        hz: Double,
        rate: Int = 44_100,
    ): File =
        runBlocking {
            val pcm = tone(seconds, hz, rate, 2)
            val gate = MuxerGate(Mp4SampleMuxer(file), 1)
            val encoder = AacEncoderSession.start(FilmSpec(2, 2, audioSampleRate = rate), gate)
            try {
                val frames = pcm.size / 2
                for (first in 0 until frames step BLOCK) {
                    val count = minOf(BLOCK, frames - first)
                    val block = pcm.copyOfRange(first * 2, (first + count) * 2)
                    encoder.write(block, count, first.toLong(), last = first + count == frames)
                }
                gate.stop()
            } finally {
                encoder.close()
                gate.release()
            }
            file
        }

    private fun tone(
        seconds: Double,
        hz: Double,
        rate: Int,
        channels: Int,
    ) = ShortArray((seconds * rate).roundToInt() * channels) {
        (AMPLITUDE * Short.MAX_VALUE * sin(2 * PI * hz * (it / channels) / rate)).roundToInt().toShort()
    }

    /** A film's sound, decoded. Levels are parts of full scale. */
    class Sound(
        val rate: Int,
        val channels: Int,
        private val pcm: ShortArray,
    ) {
        val seconds: Double get() = pcm.size / channels / rate.toDouble()

        private fun frames(
            from: Double,
            to: Double,
        ) = (from * rate).roundToInt() until minOf((to * rate).roundToInt(), pcm.size / channels)

        /** How loud [channel] is between two moments. */
        fun rms(
            from: Double,
            to: Double,
            channel: Int = 0,
        ): Double {
            val frames = frames(from, to)
            return sqrt(
                frames.sumOf { (pcm[it * channels + channel] / FULL).let { sample -> sample * sample } } /
                    frames.count(),
            )
        }

        /** The amplitude of the sine of [hz] in [channel] between two moments. */
        fun level(
            hz: Double,
            from: Double,
            to: Double,
            channel: Int = 0,
        ): Double {
            val frames = frames(from, to)
            val real = frames.sumOf { pcm[it * channels + channel] / FULL * cos(2 * PI * hz * it / rate) }
            val imaginary = frames.sumOf { pcm[it * channels + channel] / FULL * sin(2 * PI * hz * it / rate) }
            return 2 * sqrt(real * real + imaginary * imaginary) / frames.count()
        }
    }

    /** A file's audio track as the file describes it: its format, and its samples' count and first and last times. */
    class Track(
        val format: MediaFormat,
        val packets: Int,
        val firstMicros: Long,
        val lastMicros: Long,
    )

    fun mimes(file: File): List<String> {
        val extractor = MediaExtractor().apply { setDataSource(file.path) }
        return (0 until extractor.trackCount)
            .map { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!! }
            .also { extractor.release() }
    }

    fun audioTrack(file: File): Track {
        val extractor = MediaExtractor().apply { setDataSource(file.path) }
        val track = mimes(file).indexOfFirst { it.startsWith("audio/") }
        extractor.selectTrack(track)
        val times = mutableListOf<Long>()
        do {
            times += extractor.sampleTime
        } while (extractor.advance())
        return Track(
            extractor.getTrackFormat(track),
            times.size,
            times.first(),
            times.last(),
        ).also { extractor.release() }
    }

    /** Decodes [file]'s sound with the reader the film reads its music with. */
    fun sound(file: File): Sound {
        val music = DecodedMusic.open(MusicSource.of(file))
        try {
            var pcm = ShortArray(0)
            val blocks = generateSequence { music.read() }.toList()
            pcm = ShortArray(blocks.sumOf { it.size })
            var at = 0
            for (block in blocks) {
                block.copyInto(pcm, at)
                at += block.size
            }
            return Sound(music.sampleRate, music.channels, pcm)
        } finally {
            music.close()
        }
    }

    private const val WAV_HEADER = 44
    private const val BLOCK = 4_096
    private const val FULL = 32_768.0
}

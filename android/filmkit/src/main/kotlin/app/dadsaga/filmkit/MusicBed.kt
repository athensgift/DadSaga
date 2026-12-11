package app.dadsaga.filmkit

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/** Music as decoded sound: interleaved 16-bit samples, one or two channels, from its start to its end. */
internal interface PcmSource {
    val sampleRate: Int
    val channels: Int

    /** How long the music says it is, in microseconds, if it says. */
    val declaredMicros: Long?

    /** The next samples, or `null` at the music's end. Its failures are [FilmError.MusicUnreadable]. */
    fun read(): ShortArray?

    /** Back to the music's start. */
    fun rewind()
}

/** Where the film's sound goes: stereo at the film's rate. */
internal fun interface PcmSink {
    /** [frames] stereo frames, the first of which is the film's sample [first]; [last] with the film's last one. */
    suspend fun write(
        pcm: ShortArray,
        frames: Int,
        first: Long,
        last: Boolean,
    )
}

/**
 * The film's sound (ADR-0119 §2, iOS's `MusicBed`): the music looped or cut to the film's length, sample for sample,
 * at the film's rate and in stereo, with a fade at its end.
 *
 * @param pictures the time of the pictures drawn so far, in microseconds: the sound stays at most [LEAD_MICROS]
 *   ahead of it, so the file's two tracks are written side by side (ADR-0119 §3).
 */
internal class MusicBed(
    private val source: PcmSource,
    private val sink: PcmSink,
    private val sampleRate: Int,
    private val fadeOutSeconds: Double,
    private val pictures: StateFlow<Long>,
) {
    /** Writes exactly [total] samples a channel, the last block marked as the last. */
    suspend fun write(total: Long) {
        if (total <= 0) return
        source.declaredMicros?.let { if (it < SHORTEST_LOOP_MICROS) throw FilmError.MusicTooShort() }
        val fade = FadeOut(total, fadeOutSeconds, sampleRate)
        val resampler = Resampler(source.sampleRate, sampleRate)
        var written = 0L
        var passFrames = 0L
        var firstPass = true
        while (written < total) {
            currentCoroutineContext().ensureActive()
            val block = source.read()
            if (block == null) {
                // A pass with nothing in it would be read for ever.
                if (firstPass) {
                    checkWhole(passFrames)
                } else if (passFrames == 0L) {
                    throw FilmError.MusicUnreadable()
                }
                firstPass = false
                passFrames = 0
                source.rewind()
            } else {
                passFrames += block.size / source.channels
                val stereo = toStereo(block, source.channels)
                val sound = resampler.process(stereo, stereo.size / FILM_CHANNELS)
                val frames = minOf((sound.size / FILM_CHANNELS).toLong(), total - written).toInt()
                if (frames > 0) put(sound, frames, written, total, fade)
                written += frames
            }
        }
    }

    private suspend fun put(
        sound: ShortArray,
        frames: Int,
        first: Long,
        total: Long,
        fade: FadeOut,
    ) {
        fade.apply(sound, frames, first)
        val micros = AudioTiming.micros(first, sampleRate)
        pictures.first { it >= micros - LEAD_MICROS }
        sink.write(sound, frames, first, last = first + frames == total)
    }

    /** The music's first time through has ended after [frames]: too little to loop, or less than it said, fails. */
    private fun checkWhole(frames: Long) {
        val micros = AudioTiming.micros(frames, source.sampleRate)
        if (micros < SHORTEST_LOOP_MICROS) throw FilmError.MusicTooShort()
        val declared = source.declaredMicros ?: return
        if (declared - micros > END_TOLERANCE_MICROS) throw FilmError.MusicUnreadable()
    }

    companion object {
        /** The shortest music that is looped; anything shorter would be repeated thousands of times under a film. */
        const val SHORTEST_LOOP_MICROS = 500_000L

        /**
         * How far before its declared end the music may stop and still count as whole: a file's length may count
         * the silence its encoder put before the first note, which the decoder may leave out.
         */
        const val END_TOLERANCE_MICROS = 100_000L

        /** How far ahead of the pictures the sound may run. */
        const val LEAD_MICROS = 2_000_000L

        /** What [pictures] holds once every picture is drawn: the sound waits for nothing more. */
        const val PICTURES_DONE = Long.MAX_VALUE
    }
}

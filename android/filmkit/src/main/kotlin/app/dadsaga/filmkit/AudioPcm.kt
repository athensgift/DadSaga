package app.dadsaga.filmkit

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

/** The film's sound is always two channels, interleaved, 16 bits a sample (ADR-0119 §1). */
internal const val FILM_CHANNELS = 2

/** How many samples a film has and when each is heard: from the counts, never a running sum (ADR-0119 §2). */
internal object AudioTiming {
    private const val MICROS = 1_000_000L

    /** The samples per channel under [frameCount] pictures: the film's length, rounded down to a whole sample. */
    fun samples(
        frameCount: Int,
        framesPerSecond: Int,
        sampleRate: Int,
    ): Long = frameCount.toLong() * sampleRate / framesPerSecond

    /** When sample number [sample] is heard, in microseconds. */
    fun micros(
        sample: Long,
        sampleRate: Int,
    ): Long = sample * MICROS / sampleRate
}

/**
 * The music's ending (ADR-0119 §2): full volume until the last [fadeSeconds] of a film of [total] samples, then a
 * straight line down to silence. A fade longer than the film lasts the whole film; a fade of nothing is none.
 */
internal class FadeOut(
    private val total: Long,
    fadeSeconds: Double,
    sampleRate: Int,
) {
    private val fade = min(fadeSeconds * sampleRate, total.toDouble()).roundToLong()

    fun gain(sample: Long): Double = if (sample < total - fade) 1.0 else (total - sample).toDouble() / fade

    /** Turns down the [frames] stereo frames of [pcm], the first of which is the film's sample [first]. */
    fun apply(
        pcm: ShortArray,
        frames: Int,
        first: Long,
    ) {
        val from = maxOf(0L, total - fade - first).coerceAtMost(frames.toLong()).toInt()
        for (frame in from until frames) {
            val gain = gain(first + frame)
            for (channel in 0 until FILM_CHANNELS) {
                val at = frame * FILM_CHANNELS + channel
                pcm[at] = (pcm[at] * gain).roundToInt().toShort()
            }
        }
    }
}

/** One channel's samples on both sides; two channels as they are. Anything else was refused when the music opened. */
internal fun toStereo(
    pcm: ShortArray,
    channels: Int,
): ShortArray = if (channels == FILM_CHANNELS) pcm else ShortArray(pcm.size * FILM_CHANNELS) { pcm[it / FILM_CHANNELS] }

/**
 * Stereo sound at one rate made into the same sound at another (ADR-0119 §2): each output sample is the input around
 * its moment under a windowed sinc, cut off below the lower of the two rates (ADR-0119 §2 has how steeply). It keeps
 * what it still needs between calls, so the blocks may be of any size, and a loop's seam is heard as any other moment.
 *
 * An output sample needs the 32 input frames after its moment: what comes out lags what went in by that much, and the
 * music's last 32 frames never come out. The bed stops at the film's length, never at the music's, so nothing is lost.
 */
internal class Resampler(
    private val inRate: Int,
    private val outRate: Int,
) {
    private val table = kernel(CUT_OFF * min(1.0, outRate.toDouble() / inRate))

    // The frames still needed, the first of which is input frame `start`; before the music there is silence.
    private var held = FloatArray((HALF - 1) * FILM_CHANNELS)
    private var heldFrames = HALF - 1
    private var start = -(HALF - 1).toLong()

    // The next output's moment: input frame `position` and `fraction / outRate` of the way to the next.
    private var position = 0L
    private var fraction = 0

    /** The next frames of output for [frames] more stereo frames of input. */
    fun process(
        input: ShortArray,
        frames: Int,
    ): ShortArray {
        if (inRate == outRate) return input.copyOf(frames * FILM_CHANNELS)
        take(input, frames)
        val ready = ((start + heldFrames - HALF - position) * outRate - fraction + inRate - 1).floorDiv(inRate.toLong())
        val count = maxOf(0L, ready).toInt()
        val output = ShortArray(count * FILM_CHANNELS)
        for (frame in 0 until count) {
            write(output, frame)
            fraction += inRate
            position += fraction / outRate
            fraction %= outRate
        }
        drop()
        return output
    }

    private fun take(
        input: ShortArray,
        frames: Int,
    ) {
        val needed = (heldFrames + frames) * FILM_CHANNELS
        if (needed > held.size) held = held.copyOf(maxOf(needed, held.size * 2))
        for (index in 0 until frames * FILM_CHANNELS) held[heldFrames * FILM_CHANNELS + index] = input[index].toFloat()
        heldFrames += frames
    }

    private fun write(
        output: ShortArray,
        frame: Int,
    ) {
        val phase = fraction.toDouble() * PHASES / outRate
        val row = phase.toInt()
        val between = (phase - row).toFloat()
        val low = table[row]
        val high = table[row + 1]
        val first = ((position - HALF + 1 - start) * FILM_CHANNELS).toInt()
        var left = 0f
        var right = 0f
        for (tap in 0 until TAPS) {
            val weight = low[tap] + (high[tap] - low[tap]) * between
            left += held[first + tap * FILM_CHANNELS] * weight
            right += held[first + tap * FILM_CHANNELS + 1] * weight
        }
        output[frame * FILM_CHANNELS] = clip(left)
        output[frame * FILM_CHANNELS + 1] = clip(right)
    }

    /** Lets go of the frames no later output reaches back to. */
    private fun drop() {
        val unused = (position - HALF + 1 - start).toInt()
        if (unused <= 0) return
        held.copyInto(held, 0, unused * FILM_CHANNELS, heldFrames * FILM_CHANNELS)
        heldFrames -= unused
        start += unused
    }

    private fun clip(sample: Float): Short =
        sample.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

    private companion object {
        const val TAPS = 64
        const val HALF = TAPS / 2
        const val PHASES = 256

        /** Where the filter starts to close, as a part of the lower rate's half: the rest is its slope. */
        const val CUT_OFF = 0.9

        // A Blackman-Harris window: its side lobes are 92 dB down.
        private val WINDOW = doubleArrayOf(0.35875, 0.48829, 0.14128, 0.01168)

        /** The filter for every 256th of a sample, and one more so the last has a neighbour; each row sums to 1. */
        fun kernel(cutOff: Double): Array<FloatArray> =
            Array(PHASES + 1) { phase ->
                val weights =
                    DoubleArray(TAPS) { tap ->
                        val x = tap - HALF + 1 - phase.toDouble() / PHASES
                        val turn = PI * (x / HALF + 1)
                        val window =
                            WINDOW[0] - WINDOW[1] * cos(turn) + WINDOW[2] * cos(2 * turn) - WINDOW[3] * cos(3 * turn)
                        val sinc = if (x == 0.0) 1.0 else sin(PI * cutOff * x) / (PI * cutOff * x)
                        if (x <= -HALF || x >= HALF) 0.0 else sinc * window
                    }
                val sum = weights.sum()
                FloatArray(TAPS) { (weights[it] / sum).toFloat() }
            }
    }
}

package app.dadsaga.filmkit

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The film's sound as numbers (ADR-0119 §2): how many samples, when each is heard, the fade, and the resampler. */
class AudioPcmTests {
    @Test
    fun `given films of whole and odd lengths, when counted, then the samples are the film's length rounded down`() {
        assertEquals(4_320_000L, AudioTiming.samples(2_700, 30, 48_000))
        assertEquals(1_600L, AudioTiming.samples(1, 30, 48_000))
        assertEquals(1_470L, AudioTiming.samples(1, 30, 44_100))
        // 2,985 frames are 99.5 s: no drift over the longest film.
        assertEquals(4_776_000L, AudioTiming.samples(2_985, 30, 48_000))
        assertEquals(99_500_000L, AudioTiming.micros(4_776_000, 48_000))
        assertEquals(21_333L, AudioTiming.micros(1_024, 48_000))
    }

    @Test
    fun `given a 10 s film with a 3 s fade, when the gain is asked, then it is whole for 7 s, then a line down`() {
        val fade = FadeOut(480_000, 3.0, 48_000)

        assertEquals(1.0, fade.gain(0))
        assertEquals(1.0, fade.gain(335_999))
        assertEquals(1.0, fade.gain(336_000))
        assertEquals(0.5, fade.gain(408_000))
        assertEquals(1.0 / 144_000, fade.gain(479_999))
    }

    @Test
    fun `given a fade longer than the film, when the gain is asked, then the fade lasts the whole film`() {
        val fade = FadeOut(48_000, 3.0, 48_000)

        assertEquals(1.0, fade.gain(0))
        assertEquals(0.5, fade.gain(24_000))
    }

    @Test
    fun `given no fade, when applied, then every sample is as it was`() {
        val pcm = ShortArray(200) { 1_000 }

        FadeOut(100, 0.0, 48_000).apply(pcm, 100, 0)

        assertTrue(pcm.all { it == 1_000.toShort() })
    }

    @Test
    fun `given a block that crosses the fade's start, when applied, then only its faded frames are turned down`() {
        val pcm = ShortArray(20) { 1_000 }

        // A film of 100 samples whose last 10 fade; this block is samples 85 to 94.
        FadeOut(100, 10.0 / 48_000, 48_000).apply(pcm, 10, 85)

        val expected = shortArrayOf(1_000, 1_000, 1_000, 1_000, 1_000, 1_000, 900, 800, 700, 600)
        assertArrayEquals(expected, ShortArray(10) { pcm[it * 2] })
        assertArrayEquals(expected, ShortArray(10) { pcm[it * 2 + 1] })
    }

    @Test
    fun `given one channel, when made stereo, then both sides carry it, and two channels are as they were`() {
        assertArrayEquals(shortArrayOf(1, 1, 2, 2, 3, 3), toStereo(shortArrayOf(1, 2, 3), 1))
        assertArrayEquals(shortArrayOf(1, 2, 3, 4), toStereo(shortArrayOf(1, 2, 3, 4), 2))
    }

    @Test
    fun `given the film's own rate, when resampled, then the sound is as it was`() {
        val input = tone(440.0, 48_000, 1_000)

        assertArrayEquals(input, Resampler(48_000, 48_000).process(input, 1_000))
    }

    @Test
    fun `given a tone at other rates, when resampled to 48 kHz, then it has its pitch, its level and its length`() {
        for (rate in listOf(44_100, 22_050, 96_000)) {
            val output = resample(tone(1_000.0, rate, rate), rate, 48_000, block = 4_096)

            // A second of input, less the 32 frames the filter still waits for.
            val frames = output.size / 2
            assertTrue(abs(frames - (48_000 - 32 * 48_000.0 / rate)) <= 1, "$rate Hz: $frames frames")
            val steady = output.copyOfRange(2 * 4_800, 2 * 43_200)
            assertEquals(0.0, decibels(level(steady, 1_000.0, 48_000) / AMPLITUDE), 0.1, "$rate Hz: level")
            // Half a tone away there is nothing: the pitch is the tone's.
            assertTrue(decibels(level(steady, 1_030.0, 48_000) / AMPLITUDE) < -60, "$rate Hz: pitch")
            // The right side is the left's sound, not a mix or a shift of it.
            assertEquals(0.0, decibels(level(steady, 1_000.0, 48_000, channel = 1) / AMPLITUDE), 0.1)
        }
    }

    @Test
    fun `given a tone the lower rate can't carry, when resampled down, then it is gone and has not folded back`() {
        // 30 kHz at 96 kHz would fold to 18 kHz at 48 kHz.
        val output = resample(tone(30_000.0, 96_000, 96_000), 96_000, 48_000, block = 4_096)
        val steady = output.copyOfRange(2 * 4_800, 2 * 43_200)

        assertTrue(decibels(level(steady, 18_000.0, 48_000) / AMPLITUDE) < -60)
        assertTrue(decibels(rms(steady) / AMPLITUDE) < -60)
    }

    @Test
    fun `given the same sound in blocks of any size, when resampled, then what comes out is the same`() {
        val input = tone(700.0, 44_100, 20_000)

        val whole = resample(input, 44_100, 48_000, block = 20_000)

        for (block in listOf(1, 7, 1_024, 4_097)) {
            assertArrayEquals(whole, resample(input, 44_100, 48_000, block), "blocks of $block")
        }
    }

    private fun resample(
        input: ShortArray,
        from: Int,
        to: Int,
        block: Int,
    ): ShortArray {
        val resampler = Resampler(from, to)
        val output = mutableListOf<Short>()
        var at = 0
        while (at < input.size / 2) {
            val frames = minOf(block, input.size / 2 - at)
            output += resampler.process(input.copyOfRange(at * 2, (at + frames) * 2), frames).toList()
            at += frames
        }
        return output.toShortArray()
    }

    private companion object {
        const val AMPLITUDE = 16_000.0

        /** [frames] stereo frames of a sine of [hz], the same on both sides. */
        fun tone(
            hz: Double,
            rate: Int,
            frames: Int,
        ) = ShortArray(frames * 2) { (AMPLITUDE * sin(2 * PI * hz * (it / 2) / rate)).roundToInt().toShort() }

        /** The amplitude of the part of one [channel] of [pcm] that is a sine of [hz]. */
        fun level(
            pcm: ShortArray,
            hz: Double,
            rate: Int,
            channel: Int = 0,
        ): Double {
            val frames = pcm.size / 2
            var real = 0.0
            var imaginary = 0.0
            for (frame in 0 until frames) {
                val turn = 2 * PI * hz * frame / rate
                real += pcm[frame * 2 + channel] * kotlin.math.cos(turn)
                imaginary += pcm[frame * 2 + channel] * sin(turn)
            }
            return 2 * sqrt(real * real + imaginary * imaginary) / frames
        }

        fun rms(pcm: ShortArray): Double = sqrt(pcm.sumOf { it.toDouble() * it } / pcm.size)

        fun decibels(ratio: Double): Double = 20 * log10(maxOf(ratio, 1e-9))
    }
}

package app.dadsaga.filmkit

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** The film's sound (ADR-0119 §2), with music and an encoder that are lists: iOS's `FilmMusicTests`, on the JVM. */
@OptIn(ExperimentalCoroutinesApi::class)
class MusicBedTests {
    /** Music whose frame number n is the sample n + 1 on the left and its negative on the right, in blocks of 100. */
    private class Counted(
        private val frames: Int,
        override val sampleRate: Int = RATE,
        override val channels: Int = 2,
        override val declaredMicros: Long? = frames * 1_000_000L / sampleRate,
        private val passes: Int = Int.MAX_VALUE,
    ) : PcmSource {
        var rewinds = 0
        private var at = 0

        override fun read(): ShortArray? {
            if (at >= frames || rewinds >= passes) return null
            val count = minOf(BLOCK, frames - at)
            val first = at
            at += count
            return ShortArray(count * channels) {
                val value = first + it / channels + 1
                if (it % channels == 0) value.toShort() else (-value).toShort()
            }
        }

        override fun rewind() {
            rewinds++
            at = 0
        }
    }

    private class Written : PcmSink {
        val left = mutableListOf<Short>()
        val right = mutableListOf<Short>()
        val firsts = mutableListOf<Long>()
        val lasts = mutableListOf<Boolean>()

        override suspend fun write(
            pcm: ShortArray,
            frames: Int,
            first: Long,
            last: Boolean,
        ) {
            firsts += first
            lasts += last
            for (frame in 0 until frames) {
                left += pcm[frame * 2]
                right += pcm[frame * 2 + 1]
            }
        }
    }

    private val done = MutableStateFlow(MusicBed.PICTURES_DONE)

    private fun bed(
        source: PcmSource,
        sink: PcmSink,
        fade: Double = 0.0,
        pictures: MutableStateFlow<Long> = done,
    ) = MusicBed(source, sink, RATE, fade, pictures)

    @Test
    fun `given music longer than the film, when written, then it is cut at the film's last sample`() =
        runTest {
            val sink = Written()

            bed(Counted(5_000), sink).write(1_250)

            assertEquals((1..1_250).map { it.toShort() }, sink.left)
            assertEquals((1..1_250).map { (-it).toShort() }, sink.right)
            assertEquals(listOf(0L, 100L, 200L), sink.firsts.take(3))
            assertEquals(1, sink.lasts.count { it })
            assertTrue(sink.lasts.last())
        }

    @Test
    fun `given music shorter than the film, when written, then it starts again at once, as often as the film needs`() =
        runTest {
            val sink = Written()
            val source = Counted(600)

            bed(source, sink).write(1_500)

            assertEquals((0 until 1_500).map { (it % 600 + 1).toShort() }, sink.left)
            assertEquals(2, source.rewinds)
        }

    @Test
    fun `given a fade, when written, then the ending falls to silence and the rest is whole`() =
        runTest {
            val sink = Written()

            bed(Counted(4_000, declaredMicros = null), sink, fade = 0.5).write(2_000)

            assertEquals((1..1_500).map { it.toShort() }, sink.left.take(1_500))
            // A fifth of the way down the fade, sample 1,600 (the value 1,601) is at four fifths of its level.
            assertEquals(1_281, sink.left[1_600].toInt())
            assertEquals(-1_281, sink.right[1_600].toInt())
            assertEquals(4, sink.left.last().toInt())
        }

    @Test
    fun `given music in one channel at half the rate, when written, then it fills the film in stereo`() =
        runTest {
            val sink = Written()

            bed(Counted(4_000, sampleRate = RATE / 2, channels = 1), sink).write(2_000)

            assertEquals(2_000, sink.left.size)
            assertEquals(sink.left, sink.right)
            // The music's frame 500 is the film's sample 1,000.
            assertEquals(501.0, sink.left[1_000].toDouble(), 2.0)
        }

    @Test
    fun `given a tone at another rate that ends where it began, when looped, then its seam is like any other moment`() =
        runTest {
            // A second of 10 Hz at 800 samples a second, under three seconds at 1,000.
            val tone =
                object : PcmSource {
                    override val sampleRate = 800
                    override val channels = 1
                    override val declaredMicros = 1_000_000L
                    private var at = 0

                    override fun read(): ShortArray? =
                        if (at >= 800) {
                            null
                        } else {
                            ShortArray(100) { (10_000 * sin(2 * PI * 10 * (at + it) / 800)).roundToInt().toShort() }
                                .also { at += 100 }
                        }

                    override fun rewind() {
                        at = 0
                    }
                }
            val sink = Written()

            bed(tone, sink).write(3_000)

            // After the tone's own beginning, which comes out of silence.
            val worst = (100 until 3_000).maxOf { abs(sink.left[it] - 10_000 * sin(2 * PI * 10 * it / 1_000)) }
            assertTrue(worst < 20, "furthest from the unbroken tone: $worst")
        }

    @Test
    fun `given music under half a second, when written, then it is too short, by its word or by its sound`() =
        runTest {
            assertThrows<FilmError.MusicTooShort> { bed(Counted(499), Written()).write(5_000) }
            assertThrows<FilmError.MusicTooShort> { bed(Counted(499, declaredMicros = null), Written()).write(5_000) }
            // As on iOS, even under a film it would outlast.
            assertThrows<FilmError.MusicTooShort> { bed(Counted(499), Written()).write(100) }
        }

    @Test
    fun `given music that ends before it says it does, when the film needs more, then it is unreadable`() =
        runTest {
            val damaged = Counted(1_000, declaredMicros = 2_000_000)

            assertThrows<FilmError.MusicUnreadable> { bed(damaged, Written()).write(5_000) }
        }

    @Test
    fun `given music a moment shorter than it says, when looped, then it is whole`() =
        runTest {
            val sink = Written()

            bed(Counted(950, declaredMicros = 1_000_000), sink).write(2_000)

            assertEquals(2_000, sink.left.size)
        }

    @Test
    fun `given music that can't be read again, when the film needs more, then it is unreadable`() =
        runTest {
            val once = Counted(600, passes = 1)

            assertThrows<FilmError.MusicUnreadable> { bed(once, Written()).write(5_000) }
        }

    @Test
    fun `given pictures not yet drawn, when written, then the sound stays two seconds ahead until they are done`() =
        runTest {
            val sink = Written()
            val pictures = MutableStateFlow(0L)
            val writing = launch { bed(Counted(10_000), sink, pictures = pictures).write(8_000) }

            runCurrent()
            // Blocks of 100 at 1,000 a second: the block that starts at 2.0 s is written, the next waits.
            assertEquals(2_100, sink.left.size)
            pictures.value = 1_000_000
            runCurrent()
            assertEquals(3_100, sink.left.size)
            pictures.value = MusicBed.PICTURES_DONE
            runCurrent()

            assertEquals(8_000, sink.left.size)
            assertTrue(writing.isCompleted)
        }

    @Test
    fun `given sound waiting for the pictures, when cancelled, then it stops`() =
        runTest {
            val sink = Written()
            val writing = launch { bed(Counted(10_000), sink, pictures = MutableStateFlow(0L)).write(8_000) }
            runCurrent()

            writing.cancelAndJoin()

            assertEquals(2_100, sink.left.size)
            assertFalse(sink.lasts.any { it })
        }

    @Test
    fun `given a film of no length, when written, then nothing is`() =
        runTest {
            val sink = Written()

            bed(Counted(5_000), sink).write(0)

            assertTrue(sink.left.isEmpty())
        }

    private companion object {
        /** A low rate keeps the tests' numbers small: a second is 1,000 samples. */
        const val RATE = 1_000
        const val BLOCK = 100
    }
}

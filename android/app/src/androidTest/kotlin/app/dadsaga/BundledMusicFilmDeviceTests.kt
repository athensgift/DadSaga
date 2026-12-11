package app.dadsaga

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.data.BundledSoundtrackRepository
import app.dadsaga.filmkit.FilmClip
import app.dadsaga.filmkit.FilmColor
import app.dadsaga.filmkit.FilmEncoder
import app.dadsaga.filmkit.FilmMusic
import app.dadsaga.filmkit.FilmPicture
import app.dadsaga.filmkit.FilmSpec
import app.dadsaga.filmkit.FilmTimeline
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * A film made with each bundled track, through the app's own catalog and assets (ADR-0121 §6): the proof that the
 * tracks are packaged, stored uncompressed and read by the film's writer. Run by hand on the emulator
 * (`./gradlew :app:connectedDebugAndroidTest`); `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class BundledMusicFilmDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "bundled-music-film.mp4")

    @After
    fun tidy() {
        file.delete()
    }

    @Test
    fun givenEachBundledTrack_whenAFilmIsWrittenWithIt_thenTheFilmHasItsPicturesAndThatMusicFadingOut() =
        runBlocking {
            val tracks = BundledSoundtrackRepository(context.assets).fetchSoundtracks()
            val music = BundledMusic(context.assets)
            assertEquals(TRACKS, tracks.map { it.id })

            for (track in tracks) {
                val timeline =
                    FilmTimeline(
                        FilmSpec.VERTICAL,
                        List(SECONDS) { FilmClip(FRAMES_PER_SECOND, FilmPicture.Solid(FilmColor(0.08, 0.07, 0.11))) },
                        FilmMusic(music.source(track), fadeOutSeconds = 1.0),
                    )

                FilmEncoder().encode(timeline, file)

                val sound = sound(file)
                assertEquals(track.id, listOf("audio/mp4a-latm", "video/avc"), sound.mimes.sorted())
                assertEquals(track.id, FilmSpec.VERTICAL.audioSampleRate, sound.sampleRate)
                assertEquals(track.id, 2, sound.channels)
                val seconds = sound.samples.size / sound.channels / sound.sampleRate.toDouble()
                assertTrue("${track.id} lasts $seconds s", seconds in SECONDS.toDouble()..SECONDS + PRIMING_SECONDS)
                // Music, not silence, before the fade; and the fade's last twentieth of a second far under it.
                val whole = sound.rms(fromSecond = 0.0, toSecond = SECONDS - 1.0)
                val end = sound.rms(fromSecond = SECONDS - END_SECONDS, toSecond = SECONDS.toDouble())
                assertTrue("${track.id} sounds at $whole", whole > AUDIBLE)
                assertTrue("${track.id} ends at $end of $whole", end < whole / 4)
            }
        }

    private class Sound(
        val mimes: List<String>,
        val sampleRate: Int,
        val channels: Int,
        val samples: ShortArray,
    ) {
        fun rms(
            fromSecond: Double,
            toSecond: Double,
        ): Double {
            val from = (fromSecond * sampleRate).toInt() * channels
            val to = minOf(samples.size, (toSecond * sampleRate).toInt() * channels)
            return sqrt((from until to).sumOf { samples[it].toDouble() * samples[it] } / (to - from))
        }
    }

    /** The film's tracks, and its sound decoded whole. */
    private fun sound(film: File): Sound {
        val extractor = MediaExtractor().apply { setDataSource(film.path) }
        try {
            val formats = (0 until extractor.trackCount).map(extractor::getTrackFormat)
            val mimes = formats.map { it.getString(MediaFormat.KEY_MIME)!! }
            val audio = mimes.indexOfFirst { it.startsWith("audio/") }
            extractor.selectTrack(audio)
            val format = formats[audio]
            return Sound(
                mimes,
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                decoded(extractor, format),
            )
        } finally {
            extractor.release()
        }
    }

    private fun decoded(
        extractor: MediaExtractor,
        format: MediaFormat,
    ): ShortArray {
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        val samples = ArrayList<Short>()
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var fed = false
            while (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM == 0) {
                if (!fed) fed = feed(codec, extractor)
                val index = codec.dequeueOutputBuffer(info, WAIT_US)
                if (index < 0) continue
                val pcm = codec.getOutputBuffer(index)!!.order(ByteOrder.nativeOrder()).asShortBuffer()
                repeat(info.size / 2) { samples += pcm.get() }
                codec.releaseOutputBuffer(index, false)
            }
        } finally {
            codec.release()
        }
        return samples.toShortArray()
    }

    /** One packet into the decoder; `true` once the track has ended. */
    private fun feed(
        codec: MediaCodec,
        extractor: MediaExtractor,
    ): Boolean {
        val index = codec.dequeueInputBuffer(WAIT_US)
        if (index < 0) return false
        val size = extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
        val ended = size < 0
        if (ended) {
            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        } else {
            codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
            extractor.advance()
        }
        return ended
    }

    private companion object {
        /** The catalog's order, which the film sheet shows (ADR-0046 §1). */
        val TRACKS =
            listOf("saga-theme", "candles-and-confetti", "music-box-lullaby", "great-adventure", "like-yesterday")
        const val SECONDS = 4
        const val FRAMES_PER_SECOND = 30
        const val END_SECONDS = 0.05

        /** The encoder's priming, which stays in the track (ADR-0119 §6). */
        const val PRIMING_SECONDS = 0.1

        /** Of 32,768: far above an encoder's noise, far under any music. */
        const val AUDIBLE = 100.0
        const val WAIT_US = 10_000L
    }
}

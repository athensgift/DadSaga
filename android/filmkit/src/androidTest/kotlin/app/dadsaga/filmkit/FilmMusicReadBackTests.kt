package app.dadsaga.filmkit

import android.media.MediaFormat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs

/**
 * The film's music on a device (ADR-0119 §6, the Swift core's `FilmMusicTests`): three-second films written with
 * music made in the test, their sound decoded and measured. Run by hand on `spike36`, with the frame writer's tests.
 */
@RunWith(AndroidJUnit4::class)
class FilmMusicReadBackTests {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "film-music")

    init {
        folder.deleteRecursively()
        folder.mkdirs()
    }

    @After
    fun clear() {
        folder.deleteRecursively()
    }

    /** A film of three seconds: a card, a photo, a card. */
    private fun film(music: FilmMusic?) = TestFilms.timeline(List(3) { 30 to null }, music = music)

    private fun music(
        file: File,
        fadeOutSeconds: Double = 0.0,
    ) = FilmMusic(MusicSource.of(file), fadeOutSeconds)

    private suspend fun written(music: FilmMusic?): File =
        File(folder, "film.mp4").also {
            FilmEncoder().encode(film(music), it)
        }

    private suspend fun refused(music: FilmMusic): FilmError {
        val file = File(folder, "refused.mp4")
        try {
            FilmEncoder().encode(film(music), file)
        } catch (error: FilmError) {
            assertFalse("a film that failed leaves no file", file.exists())
            return error
        }
        throw AssertionError("the film was made")
    }

    @Test
    fun givenMusicLongerThanTheFilm_whenWritten_thenTheFilmHasItsPicturesAndAStereoAacTrackOfItsOwnLength() =
        runBlocking<Unit> {
            val film = written(music(TestTones.wav(File(folder, "long.wav"), 10.0, 440.0)))

            assertEquals(listOf("audio/mp4a-latm", "video/avc"), TestTones.mimes(film).sorted())
            assertEquals(90, TestFilms.readBack(film).numbers.size)
            val track = TestTones.audioTrack(film)
            assertEquals(48_000, track.format.getInteger(MediaFormat.KEY_SAMPLE_RATE))
            assertEquals(2, track.format.getInteger(MediaFormat.KEY_CHANNEL_COUNT))
            assertEquals(0, track.firstMicros)
            // The film is 3 s: its sound's last packet starts before its end, and ends within a few packets of it
            // (the encoder's own silence before the first sample is in the track too).
            assertTrue("last packet at ${track.lastMicros}", track.lastMicros < FILM_MICROS + PACKET_MICROS * 2)
            val length = track.format.getLong(MediaFormat.KEY_DURATION)
            assertTrue("the track lasts $length", length in FILM_MICROS..FILM_MICROS + PACKET_MICROS * 3)
            // Cut, not faded: as loud at the end as in the middle, on both sides.
            val sound = TestTones.sound(film)
            for (channel in 0..1) {
                assertEquals(TestTones.AMPLITUDE, sound.level(440.0, 1.0, 2.0, channel), 0.05)
                assertEquals(TestTones.AMPLITUDE, sound.level(440.0, 2.7, 2.95, channel), 0.05)
            }
        }

    @Test
    fun givenAFadeOutOfASecond_whenWritten_thenTheSoundFallsToSilenceOverTheLastSecondAndStartsWhole() =
        runBlocking<Unit> {
            val film = written(music(TestTones.wav(File(folder, "long.wav"), 10.0, 440.0), fadeOutSeconds = 1.0))

            val sound = TestTones.sound(film)
            val middle = sound.rms(1.0, 1.8)
            assertTrue("the middle is at $middle", middle > 0.3)
            assertEquals("no fade-in", middle, sound.rms(0.2, 0.4), 0.02)
            // Tenths of a second through the fade: each quieter than the one before, half way down in the middle.
            val falling = (20 until 30).map { sound.rms(it / 10.0, (it + 1) / 10.0) }
            assertEquals("the fade's windows: $falling", falling.sortedDescending(), falling)
            assertEquals(0.5, sound.rms(2.45, 2.55) / middle, 0.1)
            assertTrue("the ending is at ${falling.last()}", falling.last() < middle / 5)
        }

    @Test
    fun givenMusicOfOneSecond_whenWrittenUnderThreeSeconds_thenItPlaysOverAndOverWithNoHole() =
        runBlocking<Unit> {
            // 1,000 Hz for a second ends where it began: a seamless loop is one unbroken tone.
            val film = written(music(TestTones.wav(File(folder, "second.wav"), 1.0, 1_000.0)))

            val sound = TestTones.sound(film)
            val windows = (2 until 58).map { sound.rms(it / 20.0, (it + 1) / 20.0) }
            assertTrue("the quietest twentieth is at ${windows.min()}", windows.min() > 0.33)
            assertTrue("the loudest twentieth is at ${windows.max()}", windows.max() < 0.38)
            assertEquals(TestTones.AMPLITUDE, sound.level(1_000.0, 0.2, 2.9), 0.03)
        }

    @Test
    fun givenMusicAtOtherRatesAndInOneChannel_whenWritten_thenItSoundsAtItsOwnPitchOnBothSides() =
        runBlocking<Unit> {
            val sources =
                listOf(
                    TestTones.wav(File(folder, "mono.wav"), 5.0, 1_000.0, rate = 22_050, channels = 1),
                    TestTones.m4a(File(folder, "bundled.m4a"), 5.0, 1_000.0, rate = 44_100),
                )
            for (source in sources) {
                val sound = TestTones.sound(written(music(source)))

                for (channel in 0..1) {
                    assertEquals(source.name, TestTones.AMPLITUDE, sound.level(1_000.0, 0.5, 2.5, channel), 0.05)
                }
                // Played at the film's rate unconverted, it would sound at 1,088 or 2,177 Hz.
                assertTrue(source.name, sound.level(1_000.0 * 48_000 / 44_100, 0.5, 2.5) < 0.01)
                assertTrue(source.name, sound.level(1_000.0 * 48_000 / 22_050, 0.5, 2.5) < 0.01)
            }
        }

    @Test
    fun givenBundledLikeMusicOfOneSecond_whenLooped_thenTheFilmIsFullOfSound() =
        runBlocking<Unit> {
            val film = written(music(TestTones.m4a(File(folder, "second.m4a"), 1.0, 1_000.0)))

            // An AAC file's seam may hold a moment of its encoder's silence (ADR-0119 §2): no tenth is empty.
            val sound = TestTones.sound(film)
            val windows = (1 until 29).map { sound.rms(it / 10.0, (it + 1) / 10.0) }
            assertTrue("the quietest tenth is at ${windows.min()}", windows.min() > 0.2)
        }

    @Test
    fun givenNoMusic_whenWritten_thenTheFilmHasNoAudioTrack() =
        runBlocking<Unit> {
            assertEquals(listOf("video/avc"), TestTones.mimes(written(null)))
        }

    @Test
    fun givenMusicThatCantBeUsed_whenWriting_thenEachFailsAsItselfAndLeavesNoFile() =
        runBlocking<Unit> {
            val silent = File(folder, "silent.mp4").also { FilmEncoder().encode(film(null), it) }
            val short = TestTones.wav(File(folder, "short.wav"), 0.2, 440.0)
            val whole = TestTones.m4a(File(folder, "whole.m4a"), 5.0, 440.0)
            val half = File(folder, "half.m4a").apply { writeBytes(whole.readBytes().let { it.copyOf(it.size / 2) }) }
            val text = File(folder, "text.m4a").apply { writeText("not music") }

            assertTrue(refused(music(silent)) is FilmError.MusicHasNoAudio)
            assertTrue(refused(music(short)) is FilmError.MusicTooShort)
            assertTrue(refused(music(half)) is FilmError.MusicUnreadable)
            assertTrue(refused(music(text)) is FilmError.MusicUnreadable)
            assertTrue(refused(music(File(folder, "missing.m4a"))) is FilmError.MusicUnreadable)
            assertTrue(refused(music(whole, fadeOutSeconds = -1.0)) is FilmError.InvalidFadeOut)
            // Nothing of the films that failed is still held: the next one is whole.
            assertEquals(2, TestTones.mimes(written(music(whole))).size)
        }

    /** The Swift core's `pictureFailureStopsTheMusic`, and its other way round. */
    @Test
    fun givenAPhotoOrMusicThatFailsMidFilm_whenWriting_thenTheOtherStopsItsErrorComesBackAndNoFileIsLeft() =
        runBlocking<Unit> {
            val file = File(folder, "failing.mp4")
            val tone = TestTones.wav(File(folder, "long.wav"), 10.0, 440.0)
            try {
                FilmEncoder().encode(TestFilms.timeline(List(8) { 20 to 12 }, failAt = 5, music = music(tone)), file)
                fail("the film was made")
            } catch (error: IllegalStateException) {
                assertEquals("photo 5 can't be read", error.message)
            }
            assertFalse(file.exists())

            // Music that loses its ending while the film is written: found when its sound runs out, mid-film.
            val losing = TestTones.wav(File(folder, "losing.wav"), 10.0, 440.0)
            try {
                FilmEncoder().encode(TestFilms.timeline(List(10) { 60 to 12 }, music = music(losing)), file) {
                    if (it > 0 &&
                        losing.length() > LEFT_BYTES
                    ) {
                        RandomAccessFile(losing, "rw").use { cut -> cut.setLength(LEFT_BYTES) }
                    }
                }
                fail("the film was made")
            } catch (error: FilmError.MusicUnreadable) {
                assertFalse(error.toString(), file.exists())
            }
            assertEquals(2, TestTones.mimes(written(music(tone))).size)
        }

    @Test
    fun givenAFilmWithMusicBeingWritten_whenCancelled_thenItStopsLeavesNoFileAndTheNextIsWhole() =
        runBlocking<Unit> {
            val file = File(folder, "cancelled.mp4")
            val tone = music(TestTones.wav(File(folder, "long.wav"), 10.0, 440.0))
            val timeline = TestFilms.timeline(List(10) { 60 to 12 }, music = tone)
            val reached = CompletableDeferred<Unit>()

            val writing =
                async(Dispatchers.Default) {
                    FilmEncoder().encode(timeline, file) {
                        if (it * (timeline.frameCount + 1) >=
                            100
                        ) {
                            reached.complete(Unit)
                        }
                    }
                }
            reached.await()
            writing.cancel()
            try {
                writing.await()
                fail("the film was made")
            } catch (_: CancellationException) {
            }

            assertFalse(file.exists())
            val next = TestTones.audioTrack(written(tone))
            assertTrue(abs(next.format.getLong(MediaFormat.KEY_DURATION) - FILM_MICROS) < PACKET_MICROS * 3)
        }

    private companion object {
        const val FILM_MICROS = 3_000_000L

        /** One AAC packet: 1,024 samples at 48 kHz. */
        const val PACKET_MICROS = 21_334L

        /** What is left of ten seconds of music cut while it plays: its first three seconds. */
        const val LEFT_BYTES = 3 * 48_000 * 4L
    }
}

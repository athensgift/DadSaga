package app.dadsaga

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.data.BundledSoundtrackRepository
import app.dadsaga.presentation.film.platform.AudioFocusGate
import app.dadsaga.presentation.film.platform.MediaPlayerMusicPreviewer
import app.dadsaga.presentation.film.platform.SystemAudioFocus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.TimeSource

/**
 * The film sheet's music preview over the app's own tracks (ADR-0046 §3, ADR-0123 §4): each bundled track opens as the
 * film's writer opens it and plays its start through `MediaPlayer`, for as long as asked; a cancel stops it at once; a
 * refused focus plays nothing. Run by hand on the emulator (`./gradlew :app:connectedDebugAndroidTest`); `check`
 * compiles it.
 */
@RunWith(AndroidJUnit4::class)
class BundledMusicPreviewDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val music = BundledMusic(context.assets)
    private val tracks = runBlocking { BundledSoundtrackRepository(context.assets).fetchSoundtracks() }

    @Test
    fun givenEachBundledTrack_whenPreviewedForASecondAndAHalf_thenItPlaysThatLongAndEnds() =
        runBlocking {
            val previewer = MediaPlayerMusicPreviewer(music::source, SystemAudioFocus(context))
            for (track in tracks) {
                val start = TimeSource.Monotonic.markNow()
                withTimeout(TIMEOUT_MILLIS) { previewer.play(track, seconds = 1.5) }
                val played = start.elapsedNow().inWholeMilliseconds
                // Prepared, then played: never cut short, never past its length by more than a prepare takes.
                assertTrue("${track.id} played $played ms", played in 1_400..TIMEOUT_MILLIS)
            }
        }

    @Test
    fun givenAPreviewPlaying_whenCancelled_thenItReturnsAtOnceAndAnotherPlaysAfter() =
        runBlocking {
            val previewer = MediaPlayerMusicPreviewer(music::source, SystemAudioFocus(context))
            val playing = launch { previewer.play(tracks.first(), seconds = 20.0) }
            delay(500)
            val start = TimeSource.Monotonic.markNow()
            playing.cancel()
            playing.join()
            assertTrue(start.elapsedNow().inWholeMilliseconds < 300)

            withTimeout(TIMEOUT_MILLIS) { previewer.play(tracks.last(), seconds = 0.5) }
        }

    @Test
    fun givenTheSoundRefused_whenPreviewed_thenNothingPlaysAndItReturnsAtOnce() =
        runBlocking {
            val refused =
                object : AudioFocusGate {
                    override fun request(onLost: () -> Unit) = false

                    override fun abandon() = Unit
                }
            val start = TimeSource.Monotonic.markNow()

            MediaPlayerMusicPreviewer(music::source, refused).play(tracks.first(), seconds = 20.0)

            assertTrue(start.elapsedNow().inWholeMilliseconds < 2_000)
        }

    private companion object {
        const val TIMEOUT_MILLIS = 6_000L
    }
}

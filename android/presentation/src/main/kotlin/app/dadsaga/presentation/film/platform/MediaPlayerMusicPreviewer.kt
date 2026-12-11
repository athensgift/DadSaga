package app.dadsaga.presentation.film.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import app.dadsaga.application.Soundtrack
import app.dadsaga.filmkit.MusicSource
import app.dadsaga.presentation.film.SagaMusicPreviewing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import kotlin.math.min

/** Asks the system for the sound while a track's start plays, and gives it back (ADR-0123 §4). */
interface AudioFocusGate {
    /** `true` when the sound is the app's; [onLost] is called if another app takes it. */
    fun request(onLost: () -> Unit): Boolean

    fun abandon()
}

/** [AudioFocusGate] through `AudioManager`: a short, transient focus, as a preview is. */
class SystemAudioFocus(
    context: Context,
) : AudioFocusGate {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var request: AudioFocusRequest? = null

    override fun request(onLost: () -> Unit): Boolean {
        val focus =
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(MUSIC)
                .setOnAudioFocusChangeListener { change -> if (change < 0) onLost() }
                .build()
        request = focus
        return audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    override fun abandon() {
        request?.let { audio.abandonAudioFocusRequest(it) }
        request = null
    }
}

/**
 * Plays a bundled track's start with the platform's `MediaPlayer` (ADR-0046 §3, ADR-0123 §4), iOS's
 * `SagaMusicPreviewer`: from the track's start for at most the seconds asked, its last 1.5 s faded out, then stopped
 * and released. A track that can't be opened, a player that fails or a focus refused returns at once; another app
 * taking the sound ends it. Runs on the main thread, where `MediaPlayer` calls back.
 *
 * @param source a track as the film's writer opens it: the container's `BundledMusic`.
 */
class MediaPlayerMusicPreviewer(
    private val source: (Soundtrack) -> MusicSource,
    private val focus: AudioFocusGate,
) : SagaMusicPreviewing {
    override suspend fun play(
        track: Soundtrack,
        seconds: Double,
    ) = withContext(Dispatchers.Main.immediate) {
        val player = MediaPlayer()
        val ended = CompletableDeferred<Unit>()
        try {
            if (!prepare(player, track)) return@withContext
            if (!focus.request { ended.complete(Unit) }) return@withContext
            player.setOnCompletionListener { ended.complete(Unit) }
            player.setOnErrorListener { _, _, _ -> ended.complete(Unit).let { true } }
            player.start()
            val lengthMillis = min((seconds * MILLIS).toLong(), max(0, player.duration).toLong())
            val fadeAt = max(0L, lengthMillis - FADE_MILLIS)
            if (withTimeoutOrNull(fadeAt) { ended.await() } == null) fadeOut(player, ended)
        } catch (error: CancellationException) {
            throw error
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") error: Exception,
        ) {
            // A preview that fails is a preview that ended: the dad can choose the track all the same.
        } finally {
            runCatching { player.stop() }
            player.release()
            focus.abandon()
        }
    }

    /** Opens [track] and prepares it; `false` if it can't be played. */
    private suspend fun prepare(
        player: MediaPlayer,
        track: Soundtrack,
    ): Boolean {
        val prepared = CompletableDeferred<Boolean>()
        source(track).open().use { descriptor ->
            player.setAudioAttributes(MUSIC)
            player.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.declaredLength)
        }
        player.setOnPreparedListener { prepared.complete(true) }
        player.setOnErrorListener { _, _, _ -> prepared.complete(false).let { true } }
        player.prepareAsync()
        return prepared.await()
    }

    /** Lowers the volume in steps to nothing over the fade, unless the track ends or is taken first. */
    private suspend fun fadeOut(
        player: MediaPlayer,
        ended: CompletableDeferred<Unit>,
    ) {
        val steps = (FADE_MILLIS / STEP_MILLIS).toInt()
        for (step in 1..steps) {
            if (ended.isCompleted) return
            val volume = 1f - step.toFloat() / steps
            player.setVolume(volume, volume)
            delay(STEP_MILLIS)
        }
    }

    private companion object {
        const val MILLIS = 1000
        const val FADE_MILLIS = 1500L
        const val STEP_MILLIS = 50L
    }
}

private val MUSIC: AudioAttributes =
    AudioAttributes
        .Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

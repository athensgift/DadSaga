package app.dadsaga.presentation.film.view

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.dadsaga.presentation.shared.ScreenForegroundEffect
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException

/**
 * The made film's one `MediaPlayer` (ADR-0123 §3), drawn on a `TextureView`'s surface, which a sliding, rounded sheet
 * clips as it clips the rest. Main thread only, as `MediaPlayer`'s callbacks come on the main looper. It plays at once
 * once prepared, as iOS's, holds the audio focus while it plays and pauses when it loses it.
 *
 * @param startPosition where to start, in milliseconds: kept across a turned phone.
 * @param playsOnStart whether it plays once prepared: kept across a turned phone, `true` the first time.
 */
internal class SagaFilmPlayerState(
    context: Context,
    private val file: File,
    startPosition: Int,
    private var playsOnStart: Boolean,
) {
    var isPrepared by mutableStateOf(false)
        private set
    var isPlaying by mutableStateOf(false)
        private set

    /** The film can't be played here: sharing and saving still work (`filmCantPlay`). */
    var failed by mutableStateOf(false)
        private set

    /** Milliseconds. */
    var position by mutableIntStateOf(startPosition)
        private set
    var duration by mutableIntStateOf(0)
        private set

    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change -> if (change < 0) pause() }
            .build()
    private var player: MediaPlayer? = null
    private var surface: Surface? = null

    /** The texture is there: the player is made on it and prepared. */
    fun attach(texture: SurfaceTexture) {
        release()
        val surface = Surface(texture)
        this.surface = surface
        val player = MediaPlayer()
        this.player = player
        player.setAudioAttributes(attributes)
        player.setOnPreparedListener { prepared(it) }
        // Played to its end, or failed: a turned phone shows it stopped, as it was, and doesn't start it again.
        player.setOnCompletionListener {
            position = duration
            playsOnStart = false
            stopped()
        }
        player.setOnErrorListener { _, _, _ ->
            failed = true
            playsOnStart = false
            stopped()
            true
        }
        try {
            player.setDataSource(file.path)
            player.setSurface(surface)
            player.prepareAsync()
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") error: RuntimeException,
        ) {
            // A file the cache lost, or one the player refuses: say it can't play here.
            failed = true
        } catch (
            @Suppress("SwallowedException") error: IOException,
        ) {
            failed = true
        }
    }

    /** The texture is gone (the sheet left, the phone turned): the player goes with it. */
    fun release() {
        player?.release()
        player = null
        surface?.release()
        surface = null
        isPrepared = false
        stopped()
    }

    fun play() {
        val player = player?.takeIf { isPrepared } ?: return
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        // At the end, Play starts the film again.
        if (position >= duration) seek(0)
        player.start()
        isPlaying = true
        playsOnStart = true
    }

    /** Paused by the dad, the app leaving or another app's sound. */
    fun pause() {
        val player = player
        if (player != null && isPrepared && player.isPlaying) {
            player.pause()
            position = player.currentPosition
        }
        playsOnStart = false
        stopped()
    }

    /** While dragging, to the nearest key frame, then exactly where let go ([exact]). */
    fun seek(
        milliseconds: Int,
        exact: Boolean = true,
    ) {
        position = milliseconds.coerceIn(0, duration)
        val mode = if (exact) MediaPlayer.SEEK_CLOSEST else MediaPlayer.SEEK_PREVIOUS_SYNC
        player?.takeIf { isPrepared }?.seekTo(position.toLong(), mode)
    }

    /** Reads where the film is, while it plays. */
    fun tick() {
        val player = player ?: return
        if (isPlaying) position = player.currentPosition
    }

    /** Whether it plays once prepared again: what a turned phone keeps. */
    val wantsToPlay: Boolean get() = playsOnStart || isPlaying

    private fun prepared(player: MediaPlayer) {
        duration = player.duration
        isPrepared = true
        // A texture made again (a turned phone, a new language or look) shows nothing until a frame is drawn on it: a
        // film that won't play shows the one it stopped on. A film played to its end shows a frame just before it: some
        // decoders draw nothing for a seek to the very end.
        position = position.coerceIn(0, duration)
        if (position > 0 || !playsOnStart) {
            player.seekTo((position - END_MARGIN).coerceAtLeast(0).toLong(), MediaPlayer.SEEK_CLOSEST)
        }
        if (playsOnStart) play()
    }

    private companion object {
        /** How far before the end a played-out film's last frame is drawn from, in milliseconds. */
        const val END_MARGIN = 100
    }

    private fun stopped() {
        if (isPlaying) audio.abandonAudioFocusRequest(focus)
        isPlaying = false
    }
}

/**
 * The player of [file], kept across a turned phone by its position and whether it played; paused when the app leaves
 * the screen, released with the sheet.
 */
@Composable
internal fun rememberSagaFilmPlayerState(file: File): SagaFilmPlayerState {
    val context = LocalContext.current.applicationContext
    var savedPosition by rememberSaveable(file.path) { mutableIntStateOf(0) }
    var savedPlaying by rememberSaveable(file.path) { mutableStateOf(true) }
    val state = remember(file) { SagaFilmPlayerState(context, file, savedPosition, savedPlaying) }
    LaunchedEffect(state) {
        while (true) {
            state.tick()
            savedPosition = state.position
            savedPlaying = state.wantsToPlay
            delay(POSITION_POLL_MILLISECONDS)
        }
    }
    ScreenForegroundEffect(
        key = state,
        onStarted = {},
        onStopped = { forRecreation ->
            val playing = state.wantsToPlay
            state.pause()
            // A turned phone plays on where it was; the app leaving pauses it until the dad plays it again.
            if (forRecreation) savedPlaying = playing
        },
    )
    DisposableEffect(state) { onDispose { state.release() } }
    return state
}

private const val POSITION_POLL_MILLISECONDS = 250L

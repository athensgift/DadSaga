package app.dadsaga.filmkit

import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * The film's format: its size in pixels, frame rate and bit rates. H.264 High with stereo AAC-LC, MP4, BT.709
 * (ADR-0036 §3). The Swift core's `FilmSpec`.
 *
 * The width and height must be positive and even (H.264 halves them for colour), and every rate positive; the encoder
 * refuses any other spec with [FilmError.InvalidSpec].
 */
data class FilmSpec(
    val width: Int,
    val height: Int,
    val framesPerSecond: Int = 30,
    val videoBitRate: Int = 6_000_000,
    val audioSampleRate: Int = 48_000,
    val audioBitRate: Int = 128_000,
) {
    internal val isEncodable: Boolean
        get() =
            listOf(width, height).all { it > 0 && it % 2 == 0 } &&
                listOf(framesPerSecond, videoBitRate, audioSampleRate, audioBitRate).all { it > 0 }

    companion object {
        val VERTICAL = FilmSpec(1080, 1920)
        val WIDE = FilmSpec(1920, 1080)
    }
}

/** An opaque colour, components from 0 to 1. */
data class FilmColor(
    val red: Double,
    val green: Double,
    val blue: Double,
) {
    companion object {
        val BLACK = FilmColor(0.0, 0.0, 0.0)
    }
}

/** A clip's photo, and how the clip moves now that the photo is known. */
class FilmPhoto(
    /**
     * Upright, software (it is blurred for the backdrop), and no larger than a little over the film's size. The film
     * owns it from here and recycles it: never a bitmap a cache keeps.
     */
    val bitmap: Bitmap,
    /** Replaces the clip's own motion: one that depends on the photo, such as [FilmCamera.closest]. `null` keeps it. */
    val motion: FilmMotion? = null,
)

/** What a clip shows under its overlay. */
sealed interface FilmPicture {
    data class Solid(
        val color: FilmColor,
    ) : FilmPicture

    /** A photo, made one clip ahead of the one being written, off the drawing thread, and cancelled with the film. */
    class Image(
        val load: suspend () -> FilmPhoto,
    ) : FilmPicture
}

sealed interface FilmTransition {
    data object Cut : FilmTransition

    /**
     * The clip's first [frames] dissolve in from the previous clip's last frame. A fade as long as the clip or longer
     * is cut short, so the clip always ends as itself; the film's first clip has nothing to fade from.
     */
    data class Crossfade(
        val frames: Int,
    ) : FilmTransition
}

/** One shot of the film. */
class FilmClip(
    frames: Int,
    val picture: FilmPicture,
    val motion: FilmMotion = FilmMotion.Still,
    /**
     * Drawn over the picture: a card's words, a title; transparent where the picture shows. Loaded with the picture.
     * At the film's size it is drawn pixel for pixel; any other size is scaled evenly to fit the frame and centred. The
     * film owns the bitmap the loader returns and recycles it.
     */
    val overlay: (suspend () -> Bitmap)? = null,
    val transitionIn: FilmTransition = FilmTransition.Cut,
) {
    val frames: Int = maxOf(1, frames)

    /** How many of the clip's first frames dissolve in: at least its last frame is always the clip alone. */
    val fadeFrames: Int
        get() = (transitionIn as? FilmTransition.Crossfade)?.let { minOf(maxOf(0, it.frames), frames - 1) } ?: 0
}

/**
 * Where a film's music is read from: a file, or an asset the app carries. Opened once for a film, on the thread that
 * writes it, and closed by the film.
 */
fun interface MusicSource {
    fun open(): AssetFileDescriptor

    companion object {
        fun of(file: File): MusicSource =
            MusicSource {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                AssetFileDescriptor(descriptor, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
            }
    }
}

/**
 * A film's music (ADR-0119 §1, the Swift core's `FilmMusic`): played from its start at full volume, started again
 * from its beginning if the film outlasts it, cut at the film's end, and faded out over its last [fadeOutSeconds].
 * Any rate, one or two channels; it must last at least half a second.
 */
class FilmMusic(
    val source: MusicSource,
    val fadeOutSeconds: Double = 2.0,
)

/** Everything a film is made of. Its length is the sum of its clips' frames. */
class FilmTimeline(
    val spec: FilmSpec,
    val clips: List<FilmClip>,
    val music: FilmMusic? = null,
) {
    val frameCount: Int get() = clips.sumOf { it.frames }

    internal fun validate() {
        val refused =
            when {
                clips.isEmpty() -> FilmError.EmptyTimeline()
                !spec.isEncodable -> FilmError.InvalidSpec(spec)
                music?.fadeOutSeconds?.let { it.isFinite() && it >= 0 } == false -> FilmError.InvalidFadeOut()
                else -> null
            }
        refused?.let { throw it }
    }
}

/** Why a film couldn't be written. The file is deleted whatever the reason. */
sealed class FilmError(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    class EmptyTimeline : FilmError("no clips")

    /** A width or height that is not positive and even, or a rate that is not positive. */
    class InvalidSpec(
        val spec: FilmSpec,
    ) : FilmError("can't encode $spec")

    /** A fade-out that is negative or not a number. */
    class InvalidFadeOut : FilmError("the music's fade-out is not a length of time")

    /** The phone has no H.264 encoder that takes a surface. */
    class EncoderUnavailable : FilmError("no H.264 surface encoder")

    /** The phone has no AAC encoder. */
    class AudioEncoderUnavailable(
        cause: Throwable? = null,
    ) : FilmError("no AAC encoder", cause)

    /** The music has no sound in it. */
    class MusicHasNoAudio : FilmError("the music has no audio track")

    /** Music too short to loop under a film: under half a second. */
    class MusicTooShort : FilmError("the music is under half a second")

    /** Music that can't be decoded, or ends before it says it does: a damaged file, or sound of a kind not read. */
    class MusicUnreadable(
        cause: Throwable? = null,
    ) : FilmError("the music can't be read", cause)

    /** The encoder gave fewer or more pictures than the film has frames: one was dropped or drawn twice. */
    class FramesLost(
        val expected: Int,
        val written: Int,
    ) : FilmError("wrote $written of $expected frames")

    /** The phone ran out of room while the film was being written. */
    class NotEnoughSpace(
        cause: Throwable,
    ) : FilmError("not enough space", cause)

    class WriterFailed(
        message: String,
        cause: Throwable? = null,
    ) : FilmError(message, cause)
}

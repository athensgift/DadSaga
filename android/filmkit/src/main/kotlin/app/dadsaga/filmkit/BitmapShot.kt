package app.dadsaga.filmkit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlin.math.roundToInt

/** A clip's images as hardware bitmaps, and how its camera moves. */
internal class BitmapShot(
    val frames: Int,
    val color: FilmColor,
    val photo: Bitmap?,
    val backdrop: Bitmap?,
    val overlay: Bitmap?,
    val motion: FilmMotion,
) : FilmShot {
    override fun recycle() {
        photo?.recycle()
        backdrop?.recycle()
        overlay?.recycle()
    }
}

/**
 * Loads a clip's photo and overlay, blurs the photo's backdrop once, and keeps all three as hardware bitmaps: drawn
 * every frame without a copy to the GPU, and let go of the software copies at once.
 */
internal class BitmapShotSource(
    private val spec: FilmSpec,
) : ShotSource<BitmapShot> {
    override suspend fun load(clip: FilmClip): BitmapShot =
        coroutineScope {
            val overlay = clip.overlay?.let { async { it() } }
            // Whatever is made before a later step fails or is cancelled is let go here, not left to the collector.
            val made = mutableListOf<Bitmap>()
            try {
                val photo = (clip.picture as? FilmPicture.Image)?.load?.invoke()
                photo?.let { made += it.bitmap }
                val backdrop =
                    photo?.let {
                        Backdrop
                            .make(it.bitmap, spec)
                            .also(made::add)
                            .hardware()
                            .also(made::add)
                    }
                val picture = photo?.bitmap?.hardware()?.also(made::add)
                val card =
                    overlay
                        ?.await()
                        ?.also(made::add)
                        ?.hardware()
                        ?.also(made::add)
                BitmapShot(
                    frames = clip.frames,
                    color = (clip.picture as? FilmPicture.Solid)?.color ?: FilmColor.BLACK,
                    photo = picture,
                    backdrop = backdrop,
                    overlay = card,
                    motion = photo?.motion ?: clip.motion,
                ).also {
                    // A cancel that came after the last suspension would drop the finished shot unrecycled.
                    ensureActive()
                }
            } catch (
                @Suppress("TooGenericExceptionCaught") error: Throwable,
            ) {
                overlay?.let { pending -> if (pending.isCompleted) pending.result()?.recycle() else pending.cancel() }
                made.forEach(Bitmap::recycle)
                throw error
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun Deferred<Bitmap>.result(): Bitmap? =
        if (getCompletionExceptionOrNull() ==
            null
        ) {
            getCompleted()
        } else {
            null
        }

    private fun Bitmap.hardware(): Bitmap {
        if (config == Bitmap.Config.HARDWARE) return this
        val copy = copy(Bitmap.Config.HARDWARE, false) ?: throw FilmError.WriterFailed("no hardware copy of a picture")
        recycle()
        return copy
    }
}

/** Draws a shot's frames on a canvas, as the Swift core's `FrameCompositor` composes them (ADR-0037 §2). */
internal class FilmPainter(
    private val spec: FilmSpec,
) {
    private val filtered = Paint(Paint.FILTER_BITMAP_FLAG)
    private val matrix = Matrix()

    /**
     * Frame [local] of [shot], dissolving in from [fade]. The dissolve mixes the two frames' encoded values, where
     * Core Image mixes them in linear light: its middle is a little darker than iOS's (ADR-0118 §7).
     */
    fun draw(
        canvas: Canvas,
        shot: BitmapShot,
        local: Int,
        fade: Fade<BitmapShot>?,
    ) {
        if (fade == null) return draw(canvas, shot, local)
        draw(canvas, fade.from, fade.local)
        val alpha = (fade.progress.coerceIn(0.0, 1.0) * OPAQUE).roundToInt()
        canvas.saveLayerAlpha(0f, 0f, spec.width.toFloat(), spec.height.toFloat(), alpha)
        draw(canvas, shot, local)
        canvas.restore()
    }

    private fun draw(
        canvas: Canvas,
        shot: BitmapShot,
        local: Int,
    ) {
        val photo = shot.photo
        val backdrop = shot.backdrop
        if (photo != null && backdrop != null) {
            matrix.setScale(spec.width.toFloat() / backdrop.width, spec.height.toFloat() / backdrop.height)
            canvas.drawBitmap(backdrop, matrix, filtered)
            val camera = shot.motion.camera(local, shot.frames)
            draw(canvas, photo, FilmPlacement.photo(photo.width, photo.height, spec, camera))
        } else {
            canvas.drawColor(shot.color.argb)
        }
        shot.overlay?.let { draw(canvas, it, FilmPlacement.overlay(it.width, it.height, spec)) }
    }

    private fun draw(
        canvas: Canvas,
        bitmap: Bitmap,
        placement: Placement,
    ) {
        matrix.setScale(placement.scale.toFloat(), placement.scale.toFloat())
        matrix.postTranslate(placement.left.toFloat(), placement.top.toFloat())
        canvas.drawBitmap(bitmap, matrix, filtered)
    }

    private val FilmColor.argb: Int
        get() = Color.rgb(channel(red), channel(green), channel(blue))

    private fun channel(value: Double) = (value.coerceIn(0.0, 1.0) * OPAQUE).roundToInt()

    private companion object {
        const val OPAQUE = 255
    }
}

package app.dadsaga.filmkit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The blurred, darkened copy of a photo behind it, filling the frame (ADR-0037 §2). It never moves, so it is made once
 * per photo at a tenth of the film's size and drawn scaled up; nothing is blurred per frame (ADR-0118 §3).
 *
 * iOS blurs with a Gaussian of `width × 0.04` and lowers the brightness by 0.12 in linear light. Here three box blurs
 * of the radius that gives the same spread stand in for the Gaussian, and the darkening is the same subtraction in
 * linear light, through a table.
 */
internal object Backdrop {
    /** How much smaller than the film the backdrop is made. */
    const val SHRINK = 10
    private const val PASSES = 3
    private const val SIGMA_PER_WIDTH = 0.04
    private const val DARKENING = 0.12

    /** The backdrop's size: a tenth of the film's, at least one pixel. */
    fun width(spec: FilmSpec) = maxOf(1, spec.width / SHRINK)

    fun height(spec: FilmSpec) = maxOf(1, spec.height / SHRINK)

    /** The box radius whose [PASSES] passes spread as far as iOS's Gaussian does, at the backdrop's size. */
    fun radius(spec: FilmSpec): Int {
        val sigma = spec.width * SIGMA_PER_WIDTH / SHRINK
        // Boxes of width w, n times over, spread as a Gaussian of sigma² = n (w² − 1) / 12.
        val width = sqrt(BOX_VARIANCE * sigma * sigma / PASSES + 1)
        return ((width - 1) / 2).roundToInt()
    }

    /** The blurred and darkened backdrop of [photo], a software bitmap. */
    fun make(
        photo: Bitmap,
        spec: FilmSpec,
    ): Bitmap {
        val width = width(spec)
        val height = height(spec)
        val small = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val placement = FilmPlacement.filling(photo.width, photo.height, FilmSpec(width, height))
        val matrix =
            Matrix().apply {
                setScale(placement.scale.toFloat(), placement.scale.toFloat())
                postTranslate(placement.left.toFloat(), placement.top.toFloat())
            }
        Canvas(small).drawBitmap(photo, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        small.setPixels(blurredAndDarkened(pixels, width, height, radius(spec)), 0, width, 0, 0, width, height)
        return small
    }

    /** [pixels] (opaque ARGB, row by row) blurred with clamped edges and darkened. */
    fun blurredAndDarkened(
        pixels: IntArray,
        width: Int,
        height: Int,
        radius: Int,
    ): IntArray {
        var blurred = pixels
        repeat(PASSES) {
            blurred = box(blurred, width, height, radius, across = true)
            blurred = box(blurred, width, height, radius, across = false)
        }
        return IntArray(blurred.size) { index ->
            val pixel = blurred[index]
            OPAQUE or
                (DARKENED[pixel shr RED and BYTE] shl RED) or
                (DARKENED[pixel shr GREEN and BYTE] shl GREEN) or
                DARKENED[pixel and BYTE]
        }
    }

    private fun box(
        pixels: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        across: Boolean,
    ): IntArray {
        val out = IntArray(pixels.size)
        val count = 2 * radius + 1
        for (y in 0 until height) {
            for (x in 0 until width) {
                var red = 0
                var green = 0
                var blue = 0
                for (step in -radius..radius) {
                    val pixel =
                        if (across) {
                            pixels[y * width + (x + step).coerceIn(0, width - 1)]
                        } else {
                            pixels[(y + step).coerceIn(0, height - 1) * width + x]
                        }
                    red += pixel shr RED and BYTE
                    green += pixel shr GREEN and BYTE
                    blue += pixel and BYTE
                }
                out[y * width + x] = OPAQUE or ((red / count) shl RED) or ((green / count) shl GREEN) or (blue / count)
            }
        }
        return out
    }

    /** Each sRGB byte lowered by [DARKENING] in linear light, as Core Image's brightness does. */
    private val DARKENED =
        IntArray(BYTE + 1) { value ->
            (encode(maxOf(0.0, decode(value / BYTE.toDouble()) - DARKENING)) * BYTE).roundToInt()
        }

    /** An sRGB value in linear light. */
    private fun decode(value: Double) =
        if (value <=
            SRGB_LINEAR_LIMIT
        ) {
            value / SRGB_SLOPE
        } else {
            ((value + SRGB_OFFSET) / (1 + SRGB_OFFSET)).pow(SRGB_GAMMA)
        }

    /** A value in linear light in sRGB. */
    private fun encode(value: Double) =
        if (value <= SRGB_LINEAR_LIMIT / SRGB_SLOPE) {
            value * SRGB_SLOPE
        } else {
            (1 + SRGB_OFFSET) * value.pow(1 / SRGB_GAMMA) - SRGB_OFFSET
        }

    private const val BOX_VARIANCE = 12.0
    private const val SRGB_LINEAR_LIMIT = 0.04045
    private const val SRGB_SLOPE = 12.92
    private const val SRGB_OFFSET = 0.055
    private const val SRGB_GAMMA = 2.4

    private const val OPAQUE = -0x1000000
    private const val RED = 16
    private const val GREEN = 8
    private const val BYTE = 0xFF
}

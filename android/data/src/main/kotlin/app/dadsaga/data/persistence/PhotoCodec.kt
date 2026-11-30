package app.dadsaga.data.persistence

import java.nio.file.Path
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The only part of the photo store that needs Android's graphics (ADR-0089 §5), so the store itself is tested on the
 * JVM. Blocking: called on the IO dispatcher.
 */
internal interface PhotoCodec {
    /** [data] decoded upright, its longest side at most [maxPixelSize], as a JPEG with no metadata; `null` when it
     *  isn't an image. */
    fun jpeg(
        data: ByteArray,
        maxPixelSize: Int,
    ): ByteArray?

    /** The image in [file], the same way. */
    fun jpeg(
        file: Path,
        maxPixelSize: Int,
    ): ByteArray?

    /** The longest side of the image in [file], read from its header without decoding; `null` when it can't be read. */
    fun longestSide(file: Path): Int?
}

/** A size in pixels. */
internal data class PixelSize(
    val width: Int,
    val height: Int,
) {
    /** This size, or smaller in proportion so its longest side is [maxPixelSize]: never larger, never under 1 px. */
    fun fitting(maxPixelSize: Int): PixelSize {
        val limit = maxPixelSize.coerceAtLeast(1)
        val longest = max(width, height)
        if (longest <= limit) return this
        val scale = limit.toDouble() / longest

        fun side(length: Int) = if (length == longest) limit else (length * scale).roundToInt().coerceAtLeast(1)
        return PixelSize(side(width), side(height))
    }
}

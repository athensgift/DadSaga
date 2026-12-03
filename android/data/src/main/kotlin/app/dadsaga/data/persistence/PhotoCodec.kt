package app.dadsaga.data.persistence

import java.nio.file.Path
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The only part of the photo store that needs Android's graphics (ADR-0089 §5), so the store itself is tested on the
 * JVM. Blocking: called on the IO dispatcher.
 */
internal interface PhotoCodec {
    /** [data] decoded upright, its longest side at most [maxPixelSize], as a JPEG at [quality] (0–100) with no
     *  metadata; `null` when it isn't an image. The store writes 82, a draft copy 95 (ADR-0103 §4). */
    fun jpeg(
        data: ByteArray,
        maxPixelSize: Int,
        quality: Int,
    ): ByteArray?

    /** The image in [file], the same way. */
    fun jpeg(
        file: Path,
        maxPixelSize: Int,
        quality: Int,
    ): ByteArray?

    /** What the header of the image in [data] says, read without decoding it; `null` when it can't be read. */
    fun header(data: ByteArray): ImageHeader?

    /** The same for the image in [file]. */
    fun header(file: Path): ImageHeader?
}

/** What an image's header says: whether it is a JPEG, and its longest side in pixels (at least 1). */
internal data class ImageHeader(
    val isJpeg: Boolean,
    val longestSide: Int,
)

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

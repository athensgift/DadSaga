package app.dadsaga.data.persistence

import java.nio.file.Files
import java.nio.file.Path

/**
 * A codec with no graphics, so `FilePhotoStore` runs on the JVM (ADR-0089 §5). An "image" is bytes that start with
 * `image`; what it "encodes" starts with `jpeg:`, and a thumbnail of a stored file with `thumb<size>:`. The real codec
 * is checked on the emulator (`AndroidPhotoCodecTests`).
 */
internal class FakePhotoCodec(
    /** The longest side every stored file reports. */
    private val side: Int = 100,
) : PhotoCodec {
    /** Every size [jpeg] was asked for from data, in order. */
    val sizesAsked = mutableListOf<Int>()

    /** Every JPEG quality either [jpeg] was asked for, in order. */
    val qualitiesAsked = mutableListOf<Int>()

    override fun jpeg(
        data: ByteArray,
        maxPixelSize: Int,
        quality: Int,
    ): ByteArray? {
        sizesAsked += maxPixelSize
        qualitiesAsked += quality
        return if (data.startsWith(IMAGE)) JPEG + data else null
    }

    override fun jpeg(
        file: Path,
        maxPixelSize: Int,
        quality: Int,
    ): ByteArray? {
        qualitiesAsked += quality
        val bytes = Files.readAllBytes(file)
        return if (bytes.startsWith(JPEG)) "thumb$maxPixelSize:".toByteArray() + bytes else null
    }

    /** A JPEG for what starts with `jpeg:`, another kind of image for what starts with `image`, both of [side]. */
    override fun header(data: ByteArray): ImageHeader? =
        when {
            data.startsWith(JPEG) -> ImageHeader(isJpeg = true, longestSide = side)
            data.startsWith(IMAGE) -> ImageHeader(isJpeg = false, longestSide = side)
            else -> null
        }

    override fun header(file: Path): ImageHeader? = header(Files.readAllBytes(file))

    companion object {
        private val IMAGE = "image".toByteArray()
        val JPEG = "jpeg:".toByteArray()

        /** Bytes the codec takes for an image. */
        fun image(text: String = "x") = IMAGE + text.toByteArray()

        private fun ByteArray.startsWith(prefix: ByteArray) =
            size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
    }
}

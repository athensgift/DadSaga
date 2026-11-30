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
    /** Every size [jpeg] was asked for, in order. */
    val sizesAsked = mutableListOf<Int>()

    override fun jpeg(
        data: ByteArray,
        maxPixelSize: Int,
    ): ByteArray? {
        sizesAsked += maxPixelSize
        return if (data.startsWith(IMAGE)) JPEG + data else null
    }

    override fun jpeg(
        file: Path,
        maxPixelSize: Int,
    ): ByteArray? {
        val bytes = Files.readAllBytes(file)
        return if (bytes.startsWith(JPEG)) "thumb$maxPixelSize:".toByteArray() + bytes else null
    }

    override fun longestSide(file: Path): Int? = if (Files.readAllBytes(file).startsWith(JPEG)) side else null

    companion object {
        private val IMAGE = "image".toByteArray()
        val JPEG = "jpeg:".toByteArray()

        /** Bytes the codec takes for an image. */
        fun image(text: String = "x") = IMAGE + text.toByteArray()

        private fun ByteArray.startsWith(prefix: ByteArray) =
            size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
    }
}

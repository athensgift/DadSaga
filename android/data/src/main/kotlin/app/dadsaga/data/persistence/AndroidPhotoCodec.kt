package app.dadsaga.data.persistence

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Path
import kotlin.math.max

/**
 * The photo codec on Android's own image classes, no library (ADR-0089 §5). `ImageDecoder` applies the EXIF
 * orientation (CTS `ImageDecoderTest#testRespectOrientation`), and the JPEG `Bitmap.compress` writes carries none of
 * the original's metadata, so no location. Checked on the emulator by `AndroidPhotoCodecTests`.
 */
internal object AndroidPhotoCodec : PhotoCodec {
    private const val JPEG_TYPE = "image/jpeg"

    override fun jpeg(
        data: ByteArray,
        maxPixelSize: Int,
        quality: Int,
    ): ByteArray? =
        // `createSource` throws on an empty array instead of making a source that fails to decode.
        if (data.isEmpty()) null else encode(ImageDecoder.createSource(data), maxPixelSize, quality)

    override fun jpeg(
        file: Path,
        maxPixelSize: Int,
        quality: Int,
    ): ByteArray? = encode(ImageDecoder.createSource(file.toFile()), maxPixelSize, quality)

    override fun header(data: ByteArray): ImageHeader? =
        if (data.isEmpty()) null else header { BitmapFactory.decodeByteArray(data, 0, data.size, it) }

    override fun header(file: Path): ImageHeader? = header { BitmapFactory.decodeFile(file.toString(), it) }

    /** Bounds only, nothing decoded. A quarter turn in the EXIF never changes the longest side. */
    private fun header(decode: (BitmapFactory.Options) -> Unit): ImageHeader? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(options)
        if (options.outWidth < 1 || options.outHeight < 1) return null
        return ImageHeader(options.outMimeType == JPEG_TYPE, max(options.outWidth, options.outHeight))
    }

    // A damaged file can raise more than `IOException` from the platform's decoder; any of them is no image.
    @Suppress("TooGenericExceptionCaught")
    private fun encode(
        source: ImageDecoder.Source,
        maxPixelSize: Int,
        quality: Int,
    ): ByteArray? {
        val bitmap =
            try {
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    // `compress` isn't documented for hardware bitmaps.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    // `info.size` is the upright size, so the target agrees with the orientation the decoder applies.
                    val size = PixelSize(info.size.width, info.size.height)
                    val fitted = size.fitting(maxPixelSize)
                    if (fitted != size) decoder.setTargetSize(fitted.width, fitted.height)
                }
            } catch (_: IOException) {
                // `DecodeException` is one: not an image, or one the phone can't read.
                null
            } catch (_: RuntimeException) {
                null
            } ?: return null
        return try {
            val out = ByteArrayOutputStream()
            if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) out.toByteArray() else null
        } finally {
            bitmap.recycle()
        }
    }
}

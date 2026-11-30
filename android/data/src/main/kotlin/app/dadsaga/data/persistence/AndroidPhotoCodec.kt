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
    /** ADR-0084 §4; Swift writes 0.82. */
    private const val JPEG_QUALITY = 82

    override fun jpeg(
        data: ByteArray,
        maxPixelSize: Int,
    ): ByteArray? =
        // `createSource` throws on an empty array instead of making a source that fails to decode.
        if (data.isEmpty()) null else encode(ImageDecoder.createSource(data), maxPixelSize)

    override fun jpeg(
        file: Path,
        maxPixelSize: Int,
    ): ByteArray? = encode(ImageDecoder.createSource(file.toFile()), maxPixelSize)

    override fun longestSide(file: Path): Int? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.toString(), options)
        // Stored photos carry no EXIF, and a quarter turn never changes the longest side anyway.
        return if (options.outWidth > 0 && options.outHeight > 0) max(options.outWidth, options.outHeight) else null
    }

    private fun encode(
        source: ImageDecoder.Source,
        maxPixelSize: Int,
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
                return null
            }
        return try {
            val out = ByteArrayOutputStream()
            if (bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) out.toByteArray() else null
        } finally {
            bitmap.recycle()
        }
    }
}

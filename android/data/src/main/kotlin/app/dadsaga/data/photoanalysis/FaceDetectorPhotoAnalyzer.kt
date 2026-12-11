package app.dadsaga.data.photoanalysis

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.PointF
import android.media.FaceDetector
import app.dadsaga.application.PhotoAnalyzer
import app.dadsaga.domain.PhotoFace
import app.dadsaga.domain.PhotoRating
import app.dadsaga.domain.PhotoRegion
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

/**
 * Looks at photos with the platform's own `android.media.FaceDetector`, on the device (ADR-0047, ADR-0120): no library,
 * no Google service, nothing stored, logged or sent. It finds faces from their eyes and nothing else: it rates no
 * photo, tells no child from an adult and finds nothing that isn't a face. One photo at a time, at a small size, every
 * bitmap let go before it answers.
 */
class FaceDetectorPhotoAnalyzer internal constructor(
    private val longestSide: Int,
    private val confidence: Float,
    private val triesTurned: Boolean,
    private val dispatcher: CoroutineDispatcher,
) : PhotoAnalyzer {
    constructor() : this(LONGEST_SIDE, CONFIDENCE, triesTurned = true, Dispatchers.Default.limitedParallelism(1))

    /** The platform rates no photo (ADR-0120 §1): an entry keeps its photos in the dad's order. */
    override suspend fun rating(imageData: ByteArray): PhotoRating? = null

    /** The platform finds only faces (ADR-0120 §1): a photo with none keeps the film's plain glide. */
    override suspend fun salientObjects(imageData: ByteArray): List<PhotoRegion> = emptyList()

    /**
     * The faces, none of them told for a child's (ADR-0120 §1). A photo with no face upright is looked at again turned
     * a quarter each way, for a baby lying on their side (ADR-0120 §2).
     */
    override suspend fun faces(imageData: ByteArray): List<PhotoFace> =
        withContext(dispatcher) {
            val photo = decoded(imageData) ?: return@withContext emptyList()
            try {
                // A sliver or a speck holds no face worth a camera, and never reaches the platform's native code.
                if (minOf(photo.width, photo.height) < SHORTEST_SIDE) return@withContext emptyList()
                turns().firstNotNullOfOrNull { turn ->
                    coroutineContext.ensureActive()
                    faces(photo, turn).ifEmpty { null }
                } ?: emptyList()
            } catch (_: IllegalArgumentException) {
                // The detector refused the picture: nothing found.
                emptyList()
            } finally {
                photo.recycle()
            }
        }

    private fun turns(): List<Turn> = if (triesTurned) Turn.entries else listOf(Turn.NONE)

    /** The photo small, in the one pixel format the detector reads; `null` when the bytes aren't a photo. */
    internal fun decoded(imageData: ByteArray): Bitmap? =
        try {
            val source = ImageDecoder.createSource(ByteBuffer.wrap(imageData))
            val bitmap =
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val size = AnalysisSize.fitting(info.size.width, info.size.height, longestSide)
                    decoder.setTargetSize(size.width, size.height)
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_LOW_RAM
                }
            if (bitmap.config == Bitmap.Config.RGB_565) {
                bitmap
            } else {
                // A photo with transparency isn't decoded to 565.
                try {
                    bitmap.copy(Bitmap.Config.RGB_565, false)
                } finally {
                    bitmap.recycle()
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }

    /** The faces of [photo] as it looks [turn]ed, in the photo's own coordinates. */
    internal fun faces(
        photo: Bitmap,
        turn: Turn,
    ): List<PhotoFace> {
        if (turn == Turn.NONE) return found(photo).map { face(it, photo, turn) }
        val turned =
            Bitmap.createBitmap(
                photo,
                0,
                0,
                photo.width,
                photo.height,
                Matrix().apply { postRotate(turn.degrees) },
                false,
            )
        try {
            return found(turned).map { face(it, photo, turn) }
        } finally {
            turned.recycle()
        }
    }

    private fun found(picture: Bitmap): List<EyePair> {
        val faces = arrayOfNulls<FaceDetector.Face>(MAX_FACES)
        val count = FaceDetector(picture.width, picture.height, MAX_FACES).findFaces(picture, faces)
        val point = PointF()
        return faces.take(count).filterNotNull().filter { it.confidence() >= confidence }.map { face ->
            face.getMidPoint(point)
            EyePair(point.x.toDouble(), point.y.toDouble(), face.eyesDistance().toDouble())
        }
    }

    private fun face(
        eyes: EyePair,
        photo: Bitmap,
        turn: Turn,
    ) = PhotoFace(EyeFace.region(eyes, photo.width, photo.height, turn), isChild = null)

    internal companion object {
        /** The photo's longest side when it is looked at, in pixels (ADR-0120 §2). */
        const val LONGEST_SIDE = 640

        /** The detector's own certainty, from 0 to 1, under which a face isn't one (ADR-0120 §2). */
        const val CONFIDENCE = 0.4f

        /** The shortest side a picture needs to be looked at, in pixels (ADR-0120 §2). */
        const val SHORTEST_SIDE = 32

        /** More faces than a film frames together. */
        const val MAX_FACES = 8
    }
}

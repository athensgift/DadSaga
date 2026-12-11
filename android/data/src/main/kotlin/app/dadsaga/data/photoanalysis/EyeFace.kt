package app.dadsaga.data.photoanalysis

import app.dadsaga.domain.PhotoRegion
import kotlin.math.max
import kotlin.math.min

/**
 * A face as the platform's detector gives it (ADR-0121 §2): the point between the eyes and how far apart they are, in
 * pixels of the picture the detector looked at.
 */
internal data class EyePair(
    val midX: Double,
    val midY: Double,
    val distance: Double,
)

/** How the picture the detector looked at was turned from the photo (ADR-0121 §2). */
internal enum class Turn(
    val degrees: Float,
) {
    NONE(degrees = 0f),

    /** A quarter turn clockwise: a face lying with its top to the photo's left stands upright. */
    CLOCKWISE(degrees = 90f),

    /** A quarter turn the other way: for a face lying with its top to the photo's right. */
    COUNTERCLOCKWISE(degrees = 270f),
}

/**
 * From a pair of eyes to the box of a face, as Vision gives one on iOS: from the forehead to the chin and from ear to
 * ear (ADR-0121 §2). Pure, so its numbers are tested on the JVM; they are Android's alone, since only Android starts
 * from eyes.
 */
internal object EyeFace {
    /** The box, in eye distances: its width, its height, and how far left of and above the point between the eyes. */
    const val WIDTH = 2.4
    const val HEIGHT = 2.8
    const val LEFT = 1.2
    const val TOP = 1.1

    /**
     * The face's region in the photo. [eyes] are in the picture the detector saw, [turn] from a photo of
     * [photoWidth] × [photoHeight] pixels; the box is built upright there, turned back, and cut to the photo.
     */
    fun region(
        eyes: EyePair,
        photoWidth: Int,
        photoHeight: Int,
        turn: Turn,
    ): PhotoRegion {
        val left = eyes.midX - eyes.distance * LEFT
        val top = eyes.midY - eyes.distance * TOP
        val right = left + eyes.distance * WIDTH
        val bottom = top + eyes.distance * HEIGHT
        val width = photoWidth.toDouble()
        val height = photoHeight.toDouble()
        return when (turn) {
            Turn.NONE -> {
                unit(left / width, top / height, right / width, bottom / height)
            }

            // Turned clockwise, the photo's (x, y) was seen at (height - y, x).
            Turn.CLOCKWISE -> {
                unit(top / width, (height - right) / height, bottom / width, (height - left) / height)
            }

            // Turned the other way, at (y, width - x).
            Turn.COUNTERCLOCKWISE -> {
                unit((width - bottom) / width, left / height, (width - top) / width, right / height)
            }
        }
    }

    private fun unit(
        left: Double,
        top: Double,
        right: Double,
        bottom: Double,
    ): PhotoRegion {
        val cutLeft = left.coerceIn(0.0, 1.0)
        val cutTop = top.coerceIn(0.0, 1.0)
        return PhotoRegion.of(
            left = cutLeft,
            top = cutTop,
            width = right.coerceIn(0.0, 1.0) - cutLeft,
            height = bottom.coerceIn(0.0, 1.0) - cutTop,
        )
    }
}

/** The size a photo is decoded at to be looked at (ADR-0121 §2). */
internal data class AnalysisSize(
    val width: Int,
    val height: Int,
) {
    companion object {
        /**
         * [width] × [height] scaled down so its longest side is at most [longestSide], never up; both sides even,
         * which the detector requires of the width, and at least 2.
         */
        fun fitting(
            width: Int,
            height: Int,
            longestSide: Int,
        ): AnalysisSize {
            val scale = min(1.0, longestSide.toDouble() / max(1, max(width, height)))
            return AnalysisSize(even(width * scale), even(height * scale))
        }

        private fun even(side: Double): Int = max(2, side.toInt() / 2 * 2)
    }
}

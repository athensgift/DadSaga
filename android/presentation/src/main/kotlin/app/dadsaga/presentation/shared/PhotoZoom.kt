package app.dadsaga.presentation.shared

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

/** The viewer's zoom (ADR-0103 §12), pure: pinch and double-tap up to [MAX], panning only inside the photo. */
object PhotoZoom {
    const val MIN = 1f
    const val MAX = 4f

    /** Where a double tap goes from 1. */
    const val DOUBLE_TAP = 2f

    fun clampScale(scale: Float): Float = scale.coerceIn(MIN, MAX)

    /**
     * [offset] kept so the photo, drawn [content] large at scale 1 and centred in [viewport], never leaves an edge
     * uncovered once zoomed; at scale 1 it is centred.
     */
    fun clampOffset(
        offset: Offset,
        scale: Float,
        viewport: Size,
        content: Size,
    ): Offset {
        val maxX = maxOf((content.width * scale - viewport.width) / 2, 0f)
        val maxY = maxOf((content.height * scale - viewport.height) / 2, 0f)
        return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
    }

    /** A double tap zooms in from 1 and back out from anything else. */
    fun afterDoubleTap(scale: Float): Float = if (isZoomed(scale)) MIN else DOUBLE_TAP

    fun isZoomed(scale: Float): Boolean = scale > MIN
}

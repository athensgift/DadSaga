package app.dadsaga.presentation.shared

import kotlin.math.ceil

/** How large to ask for a photo that fills a frame, iOS's `PhotoFill`. */
object PhotoFill {
    /**
     * The longest shape, long side over short, that still fills a frame at full sharpness: a phone's camera gives 4:3
     * and 16:9. A longer photo (a panorama) fills the frame a little soft.
     */
    const val LONGEST_SHAPE = 16.0 / 9.0

    /**
     * The longest side to ask for, in pixels, for a photo filling a frame whose longest side is [sidePx]: the photo's
     * shortest side must reach it, and its shape isn't known before it loads, so it is taken to be [LONGEST_SHAPE].
     */
    fun pixelSize(sidePx: Int): Int = if (sidePx <= 0) 0 else ceil(sidePx * LONGEST_SHAPE).toInt()
}

/** The frame a whole photo is drawn in on a sheet, iOS's `WholePhoto.frameRatio`. */
object WholePhotoFrame {
    const val NARROWEST = 4f / 5f
    const val WIDEST = 16f / 9f

    /** Shown while the photo's shape isn't known yet. */
    const val UNKNOWN = 4f / 3f

    /** The frame's width over its height for a photo of [aspect] (width over height), kept between 4:5 and 16:9. */
    fun ratio(aspect: Float?): Float = aspect?.coerceIn(NARROWEST, WIDEST) ?: UNKNOWN
}

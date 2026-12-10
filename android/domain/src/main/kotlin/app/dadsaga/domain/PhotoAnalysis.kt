package app.dadsaga.domain

import kotlin.math.max
import kotlin.math.min

/**
 * How memorable a photo looks, as the device's own model rates it (ADR-0047 §2). It only chooses among the further
 * photos of one entry, for one film: never shown, stored or compared across entries (ADR-0006). Nothing rates photos on
 * Android yet (ADR-0084): without ratings an entry keeps its photos in the dad's order.
 */
data class PhotoRating(
    /** From -1, least memorable, to 1. */
    val score: Double,
    /** A screenshot, a receipt, a document: not necessarily poor, but not a moment. */
    val isUtility: Boolean,
)

/** A part of a photo in unit coordinates: (0, 0) is its top left and (1, 1) its bottom right. */
@ConsistentCopyVisibility
data class PhotoRegion private constructor(
    val left: Double,
    val top: Double,
    val width: Double,
    val height: Double,
) {
    val right: Double get() = left + width
    val bottom: Double get() = top + height

    /** The smallest region holding both. */
    fun union(other: PhotoRegion): PhotoRegion {
        val unionLeft = min(left, other.left)
        val unionTop = min(top, other.top)
        return of(
            left = unionLeft,
            top = unionTop,
            width = max(right, other.right) - unionLeft,
            height = max(bottom, other.bottom) - unionTop,
        )
    }

    /** Grown by [share] of its own size on every side, then kept inside the photo. */
    internal fun grown(share: Double): PhotoRegion {
        val grownLeft = max(0.0, left - width * share)
        val grownTop = max(0.0, top - height * share)
        return of(
            left = grownLeft,
            top = grownTop,
            width = min(1.0, right + width * share) - grownLeft,
            height = min(1.0, bottom + height * share) - grownTop,
        )
    }

    companion object {
        /** A [width] or [height] below zero is zero. */
        fun of(
            left: Double,
            top: Double,
            width: Double,
            height: Double,
        ): PhotoRegion = PhotoRegion(left, top, max(0.0, width), max(0.0, height))
    }
}

/** A face the device found in a photo: where it is, and whether it looks like a child's. Never who it is. */
data class PhotoFace(
    val region: PhotoRegion,
    /** `null` when the device couldn't tell. */
    val isChild: Boolean?,
)

/** Where a saga film's camera goes in a photo, and whether it goes to a child (ADR-0047 §3). */
data class PhotoFraming(
    val region: PhotoRegion,
    /** A child was found: the camera always moves in on them, never away. */
    val showsChild: Boolean,
)

/** What the camera of a saga film looks at in a photo (ADR-0047 §3). Pure and deterministic. */
object PhotoSubject {
    /**
     * Faces under this share of the tallest face's height, of all the faces found, are in the background, and left
     * out, a child's too.
     */
    private const val BACKGROUND_SHARE = 1.0 / 3

    /** How much a face grows on every side: hair, chin and a little air around it. */
    private const val FACE_MARGIN = 0.35

    /**
     * Whether a face is near enough to count, among all the faces found in its photo. Whoever looks at the faces asks
     * this first, so a face in the background is never looked at more closely.
     */
    fun isInForeground(
        face: PhotoRegion,
        faces: List<PhotoRegion>,
    ): Boolean = face.height >= (faces.maxOfOrNull { it.height } ?: 0.0) * BACKGROUND_SHARE

    /**
     * The subject's region, and whether it is a child's; `null` when there is no subject: the children's faces as one
     * region; all faces when none looks like a child; the salient objects when there is no face. Faces in the
     * background count for neither.
     */
    fun framing(
        faces: List<PhotoFace>,
        salientObjects: List<PhotoRegion>,
    ): PhotoFraming? {
        val regions = faces.map { it.region }
        val near = faces.filter { isInForeground(it.region, regions) }
        val children = near.filter { it.isChild == true }
        val subject =
            children
                .ifEmpty { near }
                .map { it.region.grown(FACE_MARGIN) }
                .reduceOrNull(PhotoRegion::union)
        return subject?.let { PhotoFraming(it, showsChild = children.isNotEmpty()) }
            ?: salientObjects.reduceOrNull(PhotoRegion::union)?.let { PhotoFraming(it, showsChild = false) }
    }
}

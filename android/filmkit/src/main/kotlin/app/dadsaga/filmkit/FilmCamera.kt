package app.dadsaga.filmkit

/**
 * Where the camera looks in a picture: how far in, and the point of the picture at the frame's centre, from (0, 0) at
 * its top left to (1, 1) at its bottom right.
 */
class FilmCamera(
    zoom: Double = 1.0,
    val centerX: Double = 0.5,
    val centerY: Double = 0.5,
) {
    val zoom: Double = maxOf(1.0, zoom)

    override fun equals(other: Any?): Boolean =
        other is FilmCamera && zoom == other.zoom && centerX == other.centerX && centerY == other.centerY

    override fun hashCode(): Int = listOf(zoom, centerX, centerY).hashCode()

    override fun toString(): String = "FilmCamera(zoom=$zoom, centerX=$centerX, centerY=$centerY)"

    companion object {
        /**
         * The closest camera on [focus], up to [maxZoom], that keeps all of it in the frame (ADR-0047 §3): the zoom is
         * lowered until it fits, never below 1. Centred on the focus as far as the picture allows: on a side the
         * picture fills, its edge never comes into the frame; on a side it doesn't, the picture stays in the middle.
         */
        fun closest(
            focus: FilmRegion,
            pictureWidth: Double,
            pictureHeight: Double,
            spec: FilmSpec,
            maxZoom: Double,
        ): FilmCamera {
            if (pictureWidth <= 0 || pictureHeight <= 0) return FilmCamera()
            val frameWidth = spec.width.toDouble()
            val frameHeight = spec.height.toDouble()
            // A photo is drawn whole at zoom 1.
            val baseScale = minOf(frameWidth / pictureWidth, frameHeight / pictureHeight)
            // How much of the picture the frame shows across and down, at zoom 1.
            val seenAcross = frameWidth / (pictureWidth * baseScale)
            val seenDown = frameHeight / (pictureHeight * baseScale)
            var zoom = maxZoom
            if (focus.width > 0) zoom = minOf(zoom, seenAcross / focus.width)
            if (focus.height > 0) zoom = minOf(zoom, seenDown / focus.height)
            zoom = maxOf(1.0, zoom)
            return FilmCamera(
                zoom,
                center(focus.left, focus.width, seenAcross / zoom),
                center(focus.top, focus.height, seenDown / zoom),
            )
        }

        /**
         * The centre along one side: the picture's middle where the frame shows all of it; otherwise the focus's
         * middle, moved as little as keeps the picture's edges out of the frame and, as far as the zoom allows, the
         * focus whole.
         */
        private fun center(
            start: Double,
            length: Double,
            seen: Double,
        ): Double {
            val half = seen / 2
            val lowest = maxOf(half, start + length - half)
            val highest = minOf(1 - half, start + half)
            val middle = start + length / 2
            return when {
                seen >= 1 -> MIDDLE
                lowest > highest -> minOf(1 - half, maxOf(half, middle))
                else -> minOf(highest, maxOf(lowest, middle))
            }
        }
    }
}

/** A part of a picture in unit coordinates, from (0, 0) at its top left to (1, 1) at its bottom right. */
class FilmRegion(
    val left: Double,
    val top: Double,
    width: Double,
    height: Double,
) {
    val width: Double = maxOf(0.0, width)
    val height: Double = maxOf(0.0, height)
}

sealed interface FilmMotion {
    data object Still : FilmMotion

    /** The camera glides from one view to the other over the clip, easing in and out. */
    data class KenBurns(
        val start: FilmCamera,
        val end: FilmCamera,
    ) : FilmMotion

    /** Where the camera is on frame [local] of a clip [frames] long, counted from 0. */
    fun camera(
        local: Int,
        frames: Int,
    ): FilmCamera {
        if (this !is KenBurns) return FilmCamera()
        val linear = if (frames > 1) local.toDouble() / (frames - 1) else 0.0
        // Smoothstep: 3t² − 2t³.
        val eased = linear * linear * (SMOOTHSTEP_A - 2 * linear)

        fun blend(
            first: Double,
            last: Double,
        ) = first + (last - first) * eased
        return FilmCamera(
            blend(start.zoom, end.zoom),
            blend(start.centerX, end.centerX),
            blend(start.centerY, end.centerY),
        )
    }
}

private const val SMOOTHSTEP_A = 3.0

/** The middle of a picture's side, in unit coordinates. */
private const val MIDDLE = 0.5

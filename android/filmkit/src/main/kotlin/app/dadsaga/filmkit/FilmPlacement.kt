package app.dadsaga.filmkit

/** Where a picture is drawn in the frame: scaled evenly, its top left corner at ([left], [top]). */
internal data class Placement(
    val scale: Double,
    val left: Double,
    val top: Double,
)

/** Where pictures go in the frame, as the Swift core's `FrameCompositor` places them (ADR-0037 §2, ADR-0047 §3). */
internal object FilmPlacement {
    /** The photo whole at zoom 1, then as close as the camera is, with its point aimed at the frame's centre. */
    fun photo(
        width: Int,
        height: Int,
        spec: FilmSpec,
        camera: FilmCamera,
    ): Placement =
        aimed(width, height, spec, minOf(widthScale(width, spec), heightScale(height, spec)) * camera.zoom, camera)

    /** The photo filling the frame, centred: what its blurred backdrop is made of. */
    fun filling(
        width: Int,
        height: Int,
        spec: FilmSpec,
    ): Placement = aimed(width, height, spec, maxOf(widthScale(width, spec), heightScale(height, spec)), FilmCamera())

    /** An overlay at the film's size as it is; any other size scaled evenly to fit inside the frame and centred. */
    fun overlay(
        width: Int,
        height: Int,
        spec: FilmSpec,
    ): Placement {
        val isFilmSize = width == spec.width && height == spec.height
        if (width <= 0 || height <= 0 || isFilmSize) return Placement(1.0, 0.0, 0.0)
        val scale = minOf(widthScale(width, spec), heightScale(height, spec))
        return Placement(scale, (spec.width - width * scale) / 2, (spec.height - height * scale) / 2)
    }

    /**
     * Where a picture [length] long starts along a frame side [frame] long, with [center] of it (0 to 1) aimed at the
     * frame's middle: in the middle along a side it doesn't fill; along one it fills, its edge never in the frame.
     * Swift measures up from the bottom and aims at `1 - centerY`; measured down from the top, the same rule needs no
     * flip.
     */
    fun offset(
        length: Double,
        frame: Double,
        center: Double,
    ): Double =
        if (length <=
            frame
        ) {
            (frame - length) / 2
        } else {
            minOf(0.0, maxOf(frame - length, frame / 2 - center * length))
        }

    private fun aimed(
        width: Int,
        height: Int,
        spec: FilmSpec,
        scale: Double,
        camera: FilmCamera,
    ) = Placement(
        scale,
        offset(width * scale, spec.width.toDouble(), camera.centerX),
        offset(height * scale, spec.height.toDouble(), camera.centerY),
    )

    private fun widthScale(
        width: Int,
        spec: FilmSpec,
    ) = spec.width.toDouble() / width

    private fun heightScale(
        height: Int,
        spec: FilmSpec,
    ) = spec.height.toDouble() / height
}

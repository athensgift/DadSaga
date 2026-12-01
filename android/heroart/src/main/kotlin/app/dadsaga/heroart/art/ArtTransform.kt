package app.dadsaga.heroart.art

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * An affine map, as `x' = a·x + c·y + tx`, `y' = b·x + d·y + ty`, in design units, y down. The one transform the
 * renderer draws a node with and the tests place a part with, so the two can't disagree about the order.
 */
internal data class Affine(
    val a: Double,
    val b: Double,
    val c: Double,
    val d: Double,
    val tx: Double,
    val ty: Double,
) {
    fun apply(point: ArtVector): ArtVector = ArtVector(a * point.x + c * point.y + tx, b * point.x + d * point.y + ty)

    /** [first], then this map: `this.after(first).apply(p) == this.apply(first.apply(p))`. */
    fun after(first: Affine): Affine =
        Affine(
            a = a * first.a + c * first.b,
            b = b * first.a + d * first.b,
            c = a * first.c + c * first.d,
            d = b * first.c + d * first.d,
            tx = a * first.tx + c * first.ty + tx,
            ty = b * first.tx + d * first.ty + ty,
        )

    companion object {
        val IDENTITY = Affine(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)

        fun translation(
            x: Double,
            y: Double,
        ): Affine = Affine(1.0, 0.0, 0.0, 1.0, x, y)

        fun scale(
            x: Double,
            y: Double,
        ): Affine = Affine(x, 0.0, 0.0, y, 0.0, 0.0)

        /** Clockwise on screen for positive degrees, since y points down. */
        fun rotation(degrees: Double): Affine {
            val radians = degrees * PI / HALF_TURN
            val cos = cos(radians)
            val sin = sin(radians)
            return Affine(cos, sin, -sin, cos, 0.0, 0.0)
        }

        private const val HALF_TURN = 180.0
    }
}

/** Where a node's own frame sits in its parent's (`contract/README.md`, "What a node means"). */
internal object ArtTransform {
    /**
     * From the node's centre to its parent's: scale about its pivot, then rotate about its pivot, then offset.
     * `T(offset) · T(pr) · R · T(−pr) · T(ps) · S · T(−ps)`.
     */
    fun of(node: ArtNode): Affine {
        val scale =
            node.scale?.let {
                Affine
                    .translation(it.pivot.x, it.pivot.y)
                    .after(Affine.scale(it.x, it.y))
                    .after(Affine.translation(-it.pivot.x, -it.pivot.y))
            } ?: Affine.IDENTITY
        val rotation =
            node.rotation?.let {
                Affine
                    .translation(it.pivot.x, it.pivot.y)
                    .after(Affine.rotation(it.degrees))
                    .after(Affine.translation(-it.pivot.x, -it.pivot.y))
            } ?: Affine.IDENTITY
        return Affine.translation(node.offset.x, node.offset.y).after(rotation).after(scale)
    }
}

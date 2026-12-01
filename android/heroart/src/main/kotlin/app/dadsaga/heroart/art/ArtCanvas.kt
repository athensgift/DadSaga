package app.dadsaga.heroart.art

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.designsystem.DSColor
import app.dadsaga.heroart.R
import kotlin.math.ceil
import app.dadsaga.designsystem.R as DesignSystemR

/**
 * Draws [node] on one Compose canvas (ADR-0093 §5), its design canvas of [canvas] scaled to the composable's height,
 * the root's centre at the composable's centre. Every node goes through `ArtView`'s order: content, clip, opacity,
 * effects, then the scale, rotation and offset of [ArtTransform].
 */
@Composable
internal fun ArtCanvas(
    node: ArtNode,
    canvas: ArtSize,
    modifier: Modifier = Modifier,
) {
    val colors = DSColor
    val palette = remember(colors) { ArtPalette { colors.pair(it) } }
    val textSecondary = colors.textSecondary
    val symbols = buildMap { for ((name, drawable) in ART_SYMBOLS) put(name, painterResource(drawable)) }
    val glowLayers = rememberGlowLayers(node)
    Canvas(modifier) {
        val pixelsPerUnit = size.height / canvas.height.toFloat()
        val drawing = ArtDrawing(palette, textSecondary, symbols, glowLayers.layers, pixelsPerUnit)
        // Centred, as iOS's frame centres the figure, whatever width the composable is given.
        translate(size.width / 2, size.height / 2) {
            scale(pixelsPerUnit, pixelsPerUnit, pivot = Offset.Zero) {
                with(drawing) { drawNode(node, ROOT) }
            }
        }
    }
}

/** The symbols the builders name, iOS's SF Symbols, as the Material Symbols drawn for them (ADR-0092 §5). */
internal val ART_SYMBOLS: Map<String, Int> =
    mapOf(
        "bolt.fill" to R.drawable.symbol_bolt_fill,
        "lightbulb.fill" to DesignSystemR.drawable.symbol_lightbulb_fill,
        "star.fill" to R.drawable.symbol_star_fill,
    )

/** One graphics layer per glowing node, keyed by its path. */
@Composable
private fun rememberGlowLayers(node: ArtNode): GlowLayers {
    val paths = glowPaths(node, ROOT)
    val graphics = LocalGraphicsContext.current
    return remember(paths, graphics) { GlowLayers(graphics, paths) }
}

/** Released when forgotten or abandoned, as `rememberGraphicsLayer` releases its own. */
private class GlowLayers(
    private val graphics: GraphicsContext,
    paths: List<String>,
) : RememberObserver {
    val layers: Map<String, GraphicsLayer> = paths.associateWith { graphics.createGraphicsLayer() }

    override fun onRemembered() = Unit

    override fun onForgotten() = release()

    override fun onAbandoned() = release()

    private fun release() = layers.values.forEach(graphics::releaseGraphicsLayer)
}

private fun glowPaths(
    node: ArtNode,
    parent: String,
): List<String> {
    val path = "$parent/${node.part}"
    val own = if (node.effects.any { it is ArtEffect.Glow }) listOf(path) else emptyList()
    return own + node.children.flatMap { glowPaths(it, path) }
}

private const val ROOT = ""

/** Resolves a colour reference's pair in the theme's appearance. */
internal fun interface ArtPalette {
    fun pair(pair: ColorPair): Color
}

/** One frame's drawing: what the composable resolved, and the walk over the tree. */
private class ArtDrawing(
    private val palette: ArtPalette,
    private val textSecondary: Color,
    private val symbols: Map<String, Painter>,
    private val glowLayers: Map<String, GraphicsLayer>,
    /** Device pixels per design unit at the root, for the glow's offscreen layer and the symbols' rasters. */
    private val pixelsPerUnit: Float,
) {
    fun color(color: ArtColor): Color {
        val base =
            when (val ref = color.ref) {
                is ArtColor.Ref.Ink -> palette.pair(ref.ink.pair)
                is ArtColor.Ref.Skin -> palette.pair(ref.skin.pair(ref.part))
                is ArtColor.Ref.Hair -> palette.pair(ref.color.pair)
                is ArtColor.Ref.Clothes -> palette.pair(ref.stage.clothesPair(ref.part))
                ArtColor.Ref.TextSecondary -> textSecondary
            }
        return base.copy(alpha = base.alpha * color.opacity.toFloat())
    }

    fun DrawScope.drawNode(
        node: ArtNode,
        parent: String,
    ) {
        val path = "$parent/${node.part}"
        withTransform({ transform(ArtTransform.of(node).toMatrix()) }) {
            drawEffects(node, path, node.effects.size)
        }
    }

    /** The node with its first [count] effects, each acting on what the ones before it drew. */
    private fun DrawScope.drawEffects(
        node: ArtNode,
        path: String,
        count: Int,
    ) {
        if (count == 0) {
            drawContent(node, path)
            return
        }
        val inner: DrawScope.() -> Unit = { drawEffects(node, path, count - 1) }
        val bounds = ArtBounds.of(node).inflate(ArtBounds.margin(node.effects.take(count)))
        when (val effect = node.effects[count - 1]) {
            is ArtEffect.Outline -> outlined(effect, bounds, OUTLINE_SHIFTS.size, inner)
            is ArtEffect.Glow -> glowing(effect, bounds, glowLayers.getValue(path), inner)
        }
    }

    /**
     * SwiftUI's four chained hard shadows: each draws everything before it, shifted and tinted with the outline's
     * colour at its alpha, beneath it.
     */
    private fun DrawScope.outlined(
        outline: ArtEffect.Outline,
        bounds: Rect,
        depth: Int,
        inner: DrawScope.() -> Unit,
    ) {
        if (depth == 0) {
            inner()
            return
        }
        val (dx, dy) = OUTLINE_SHIFTS[depth - 1]
        val width = outline.width.toFloat()
        val tint = Paint().apply { colorFilter = ColorFilter.tint(color(outline.color), BlendMode.SrcIn) }
        drawIntoCanvas { it.saveLayer(bounds, tint) }
        translate(dx * width, dy * width) { outlined(outline, bounds, depth - 1, inner) }
        drawIntoCanvas { it.restore() }
        outlined(outline, bounds, depth - 1, inner)
    }

    /**
     * One soft shadow: the drawing recorded at the device's resolution into [layer], tinted and blurred beneath it.
     * `BlurMaskFilter` isn't hardware-accelerated, so the blur is the layer's render effect.
     */
    private fun DrawScope.glowing(
        glow: ArtEffect.Glow,
        bounds: Rect,
        layer: GraphicsLayer,
        inner: DrawScope.() -> Unit,
    ) {
        val scale = pixelsPerUnit
        val size = IntSize(ceil(bounds.width * scale).toInt(), ceil(bounds.height * scale).toInt())
        if (size.width > 0 && size.height > 0) {
            layer.record(size) {
                scale(scale, scale, pivot = Offset.Zero) { translate(-bounds.left, -bounds.top) { inner() } }
            }
            layer.colorFilter = ColorFilter.tint(color(glow.color), BlendMode.SrcIn)
            val radius = glow.radius.toFloat() * scale * GLOW_BLUR
            layer.renderEffect = if (radius > 0f) BlurEffect(radius, radius) else null
            withTransform({
                translate(bounds.left, bounds.top)
                scale(1 / scale, 1 / scale, pivot = Offset.Zero)
            }) {
                // Twice: SwiftUI's shadow blooms as strong as two of Compose's blurs, by eye against iOS.
                repeat(GLOW_PASSES) { drawLayer(layer) }
            }
        }
        inner()
    }

    /** The content in the node's frame, clipped and faded: a shape, a symbol, or the children back to front. */
    private fun DrawScope.drawContent(
        node: ArtNode,
        path: String,
    ) {
        when (val content = node.content) {
            is ArtContent.Shape -> drawLeaf(content, node.clip, node.opacity.toFloat(), ::color)
            is ArtContent.Symbol -> drawSymbol(content, node.opacity.toFloat())
            is ArtContent.Group -> content.children.forEach { drawNode(it, path) }
        }
    }

    /**
     * A Material Symbol in a square larger than the point size, as an SF Symbol's glyph fills its font. Drawn at the
     * root's resolution (an ancestor's own scale aside): a vector painter rasterizes at the size it is given,
     * in the scope's units.
     */
    private fun DrawScope.drawSymbol(
        symbol: ArtContent.Symbol,
        opacity: Float,
    ) {
        val painter = symbols.getValue(symbol.name)
        val side = (symbol.pointSize * SYMBOL_BOX).toFloat() * pixelsPerUnit
        scale(1 / pixelsPerUnit, 1 / pixelsPerUnit, pivot = Offset.Zero) {
            translate(-side / 2, -side / 2) {
                with(painter) {
                    draw(Size(side, side), alpha = opacity, colorFilter = ColorFilter.tint(color(symbol.color)))
                }
            }
        }
    }

    private companion object {
        /** +width and −width horizontally, then vertically, as `heroOutline` chained them. */
        val OUTLINE_SHIFTS = listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)

        /** SwiftUI's shadow radius against Compose's blur radius, matched by eye against iOS. */
        const val GLOW_BLUR = 1.5f
        const val GLOW_PASSES = 2

        /** A Material Symbol's 24 px box against the point size, so the glyph reads as large as iOS's, by eye. */
        const val SYMBOL_BOX = 1.6
    }
}

/** The affine map as Compose's 4 × 4 matrix. */
internal fun Affine.toMatrix(): Matrix =
    // Column by column: x's image, y's, z's, then the translation.
    Matrix(
        floatArrayOf(
            a.toFloat(),
            b.toFloat(),
            0f,
            0f,
            c.toFloat(),
            d.toFloat(),
            0f,
            0f,
            0f,
            0f,
            1f,
            0f,
            tx.toFloat(),
            ty.toFloat(),
            0f,
            1f,
        ),
    )

package app.dadsaga.heroart

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.widget.FrameLayout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import app.dadsaga.designsystem.ColorPair
import app.dadsaga.designsystem.DSText
import app.dadsaga.heroart.art.ART_SYMBOLS
import app.dadsaga.heroart.art.ArtDrawing
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPalette
import app.dadsaga.heroart.art.ArtSize
import app.dadsaga.heroart.art.EffectLayers
import kotlin.math.roundToInt

/** A figure [ArtStill] draws: the dad or a child, at rest, never cheering. */
sealed interface StillFigure {
    /** As [HeroAvatar] draws him; `features` `null` is the standard look, with the hair colour of [skin]. */
    class Hero(
        val style: HeroStyle,
        val skin: AvatarSkin,
        val features: HeroFeatures?,
        val items: List<HeroItem>,
        val medals: Int,
    ) : StillFigure

    /** As [ChildAvatar] draws them. */
    class Child(
        val stage: ChildStage,
        val gender: ChildGender,
        val skin: AvatarSkin,
        val traits: Set<ChildTrait>,
        val features: ChildFeatures = ChildFeatures.STANDARD,
    ) : StillFigure

    /** The figure's width against its height: its design canvas's, as the avatars' `ASPECT_RATIO`. */
    val aspectRatio: Double
        get() = canvas.width / canvas.height
}

/** [figure], [height] pixels high, its frame's top-left corner at ([left], [top]). */
class PlacedFigure(
    val figure: StillFigure,
    val left: Float,
    val top: Float,
    val height: Float,
)

/**
 * The avatars drawn still into a bitmap, outside any composition (ADR-0122 §5): the film's opening, whose cards are
 * drawn off screen. Through the same description and renderer as [HeroAvatar] and [ChildAvatar] (ADR-0093 §5), in the
 * dark appearance the film always has, the glow's blur included: the drawing is recorded into a graphics layer and the
 * layer read back as a bitmap, so no window is needed.
 */
object ArtStill {
    /**
     * A software ARGB bitmap [width] × [height], transparent but for [figures], drawn in order. The caller owns it and
     * recycles it.
     */
    suspend fun draw(
        context: Context,
        width: Int,
        height: Int,
        figures: List<PlacedFigure>,
    ): Bitmap {
        val graphics = GraphicsContext(FrameLayout(context))
        val layers = EffectLayers(graphics)
        val root = graphics.createGraphicsLayer()
        try {
            val measurer = TextMeasurer(createFontFamilyResolver(context), STILL_DENSITY, LayoutDirection.Ltr)
            val symbols = ART_SYMBOLS.mapValues { (_, drawable) -> DrawablePainter(context.getDrawable(drawable)!!) }
            root.record(STILL_DENSITY, LayoutDirection.Ltr, IntSize(width, height)) {
                figures.forEachIndexed { index, placed ->
                    drawFigure(placed, "$index", ArtDrawingSource(symbols, measurer, layers))
                }
            }
            val drawn = root.toImageBitmap().asAndroidBitmap()
            return try {
                drawn.copy(Bitmap.Config.ARGB_8888, false)
            } finally {
                drawn.recycle()
            }
        } finally {
            layers.releaseAll()
            graphics.releaseGraphicsLayer(root)
        }
    }

    private class ArtDrawingSource(
        val symbols: Map<String, Painter>,
        val measurer: TextMeasurer,
        val layers: EffectLayers,
    )

    private fun DrawScope.drawFigure(
        placed: PlacedFigure,
        path: String,
        source: ArtDrawingSource,
    ) {
        val canvas = placed.figure.canvas
        val pixelsPerUnit = placed.height / canvas.height.toFloat()
        val drawing =
            ArtDrawing(DARK, TEXT_SECONDARY, source.symbols, source.measurer, source.layers, pixelsPerUnit)
        // The design canvas's centre at the frame's, as [ArtCanvas] centres the root.
        translate(placed.left + (canvas.width * pixelsPerUnit / 2).toFloat(), placed.top + placed.height / 2) {
            scale(pixelsPerUnit, pixelsPerUnit, pivot = Offset.Zero) {
                with(drawing) { drawNode(placed.figure.node(), path) }
            }
        }
    }

    /** The film is always dark (ADR-0036 §4). */
    private val DARK = ArtPalette { pair: ColorPair -> Color(OPAQUE or pair.dark) }
    private val TEXT_SECONDARY = Color(OPAQUE or DSText.secondary.dark)
    private const val OPAQUE = 0xFF shl 24

    /** One pixel a point: the art scales with its height alone. */
    private val STILL_DENSITY = Density(1f, 1f)
}

internal val StillFigure.canvas: ArtSize
    get() =
        when (this) {
            is StillFigure.Hero -> HeroFigureArt.CANVAS
            is StillFigure.Child -> ChildFigureArt.CANVAS
        }

private fun StillFigure.node(): ArtNode =
    when (this) {
        is StillFigure.Hero -> {
            HeroFigureArt.figure(
                style,
                skin,
                features ?: HeroFeatures(hairColor = skin.naturalHair),
                HeroEquipment(items, medals),
                HeroPose.REST,
                isCheering = false,
            )
        }

        is StillFigure.Child -> {
            ChildFigureArt.figure(stage, gender, skin, traits, HeroPose.REST, isCheering = false, features)
        }
    }

/** A vector drawable as a painter, outside a composition, where `painterResource` can't be called. */
private class DrawablePainter(
    drawable: Drawable,
) : Painter() {
    private val drawable = drawable.mutate()
    private var alpha = 1f

    override val intrinsicSize: Size
        get() = Size(drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())

    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        drawable.colorFilter = colorFilter?.asAndroidColorFilter()
        return true
    }

    override fun DrawScope.onDraw() {
        drawable.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
        drawable.alpha = (alpha * MAX_ALPHA).roundToInt()
        drawIntoCanvas { drawable.draw(it.nativeCanvas) }
    }

    private companion object {
        const val MAX_ALPHA = 255
    }
}

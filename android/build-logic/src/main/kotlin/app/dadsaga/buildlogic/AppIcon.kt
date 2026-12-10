package app.dadsaga.buildlogic

import groovy.json.JsonSlurper
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToInt

/** A shape of the icon's drawing, in the icon's own 1024-unit square. */
sealed interface IconShape {
    data class Circle(
        val x: Double,
        val y: Double,
        val radius: Double,
    ) : IconShape

    data class RoundedRectangle(
        val x: Double,
        val y: Double,
        val width: Double,
        val height: Double,
        val radius: Double,
    ) : IconShape

    /** One quadratic curve, drawn as a line of [width] with round ends. */
    data class Line(
        val from: Pair<Double, Double>,
        val control: Pair<Double, Double>,
        val to: Pair<Double, Double>,
        val width: Double,
    ) : IconShape
}

data class IconPart(
    val shape: IconShape,
    val rgb: Int,
)

/** iOS's app icon without its glass: a ground from [top] to [bottom], and the [parts] over it, the backmost first. */
data class AppIcon(
    val top: Int,
    val bottom: Int,
    val parts: List<IconPart>,
) {
    companion object {
        /** The side of the square the icon is drawn in: what iOS shows of it, edge to edge. */
        const val SIZE = 1024
    }
}

/**
 * Reads iOS's Icon Composer document (ADR-0025), the one source of both apps' icon (ADR-0084 §3). It knows what the
 * icon uses and refuses the rest, so a change in Icon Composer either reaches Android or fails the build. The group's
 * shadow and translucency are Liquid Glass's, which Android doesn't draw.
 */
object AppIconReader {
    const val PATH = "App/Resources/AppIcon.icon"

    private val color = Regex("""srgb:([0-9.]+),([0-9.]+),([0-9.]+),1\.0+""")
    private val translation = Regex("""translate\((-?[0-9.]+) (-?[0-9.]+)\)""")
    private val curve = Regex("""M([0-9.]+) ([0-9.]+) Q([0-9.]+) ([0-9.]+) ([0-9.]+) ([0-9.]+)""")
    private val hex = Regex("#[0-9A-Fa-f]{6}")
    private val inherited = setOf("fill", "stroke", "stroke-width", "stroke-linecap")
    private val ownAttributes =
        mapOf(
            "g" to setOf("transform"),
            "circle" to setOf("cx", "cy", "r"),
            "rect" to setOf("x", "y", "width", "height", "rx"),
            "path" to setOf("d"),
        )
    private const val CHANNEL = 255
    private const val BYTE = 8
    private const val HEX = 16

    /** @throws IllegalArgumentException naming what the icon has that Android's can't be made from. */
    fun read(icon: File): AppIcon {
        val root = JsonSlurper().parse(icon.resolve("icon.json")).fields("icon.json")
        root.only("icon.json", "fill", "groups", "supported-platforms")
        val fill = root["fill"].fields("fill")
        fill.only("fill", "linear-gradient")
        val stops = fill["linear-gradient"].items("linear-gradient").map { rgb(it.toString()) }
        require(stops.size == 2) { "icon.json: the gradient must have two colours, not ${stops.size}." }
        // Icon Composer lists the frontmost first; Android draws the backmost first.
        val layers =
            root["groups"].items("groups").asReversed().flatMap { item ->
                val group = item.fields("a group")
                group.only("a group", "layers", "shadow", "translucency")
                group["layers"].items("layers").asReversed().map { layer ->
                    layer.fields("a layer").also { it.only("a layer", "image-name", "name") }["image-name"].toString()
                }
            }
        val parts = layers.flatMap { layer(icon.resolve("Assets/$it")) }
        require(parts.isNotEmpty()) { "icon.json: the icon has no drawing." }
        return AppIcon(stops.first(), stops.last(), parts)
    }

    private fun Any?.fields(what: String): Map<*, *> =
        requireNotNull(this as? Map<*, *>) { "icon.json: $what must be an object." }

    private fun Any?.items(what: String): List<*> =
        requireNotNull(this as? List<*>) { "icon.json: $what must be an array." }

    private fun Map<*, *>.only(
        what: String,
        vararg known: String,
    ) {
        val unknown = keys - known.toSet()
        require(
            unknown.isEmpty(),
        ) { "icon.json: $what has ${unknown.joinToString()}, which Android's icon doesn't draw." }
    }

    private fun rgb(text: String): Int {
        val match = requireNotNull(color.matchEntire(text)) { "icon.json: $text isn't an opaque srgb: colour." }
        return match.groupValues.drop(1).fold(0) { rgb, channel ->
            (rgb shl BYTE) or (channel.toDouble() * CHANNEL).roundToInt().coerceAtMost(CHANNEL)
        }
    }

    private fun layer(file: File): List<IconPart> {
        val svg =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(file)
                .documentElement
        val viewBox = "0 0 ${AppIcon.SIZE} ${AppIcon.SIZE}"
        require(svg.tagName == "svg" && svg.getAttribute("viewBox") == viewBox) {
            "${file.name} must be an svg with the viewBox $viewBox."
        }
        svg.only(file.name, setOf("xmlns", "viewBox", "width", "height"))
        return svg.parts(Context(file.name))
    }

    /** What an element takes from those around it. */
    private data class Context(
        val file: String,
        val x: Double = 0.0,
        val y: Double = 0.0,
        val paint: Map<String, String> = emptyMap(),
    )

    private fun Element.only(
        file: String,
        known: Set<String>,
    ) {
        val names = (0 until attributes.length).map { attributes.item(it).nodeName }
        val unknown = names - known
        require(
            unknown.isEmpty(),
        ) { "$file: <$tagName> has ${unknown.joinToString()}, which Android's icon doesn't draw." }
    }

    private fun Element.parts(around: Context): List<IconPart> =
        (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }.flatMap { element ->
            val own =
                requireNotNull(ownAttributes[element.tagName]) {
                    "${around.file}: <${element.tagName}> isn't a shape Android's icon draws."
                }
            element.only(around.file, own + inherited)
            val paint =
                around.paint + inherited.filter(element::hasAttribute).associateWith { element.getAttribute(it) }
            val context = around.copy(paint = paint)
            if (element.tagName == "g") {
                element.parts(context.moved(element.getAttribute("transform")))
            } else {
                listOf(element.part(context))
            }
        }

    private fun Context.moved(transform: String): Context {
        if (transform.isEmpty()) return this
        val match = requireNotNull(translation.matchEntire(transform)) { "$file: $transform isn't translate(x y)." }
        val (dx, dy) = match.destructured
        return copy(x = x + dx.toDouble(), y = y + dy.toDouble())
    }

    private fun Element.part(context: Context): IconPart {
        val isLine = tagName == "path"
        // A filled shape has no stroke, and a line no fill, whose SVG default is black.
        val (drawn, other) = if (isLine) "stroke" to "fill" else "fill" to "stroke"
        val paint = context.paint
        val isOtherNone = if (isLine) paint[other] == "none" else paint[other] in setOf(null, "none")
        val rgb = paint[drawn]?.takeIf(hex::matches)
        require(rgb != null && isOtherNone) {
            "${context.file}: <$tagName> must have a #RRGGBB $drawn and no $other."
        }
        val shape =
            when (tagName) {
                "circle" -> circle(context)
                "rect" -> rectangle(context)
                else -> line(context)
            }
        return IconPart(shape, rgb.drop(1).toInt(HEX))
    }

    private fun Element.circle(context: Context) =
        IconShape.Circle(
            x = context.x + number(context, "cx"),
            y = context.y + number(context, "cy"),
            radius = number(context, "r"),
        )

    private fun Element.rectangle(context: Context): IconShape.RoundedRectangle {
        val rectangle =
            IconShape.RoundedRectangle(
                x = context.x + number(context, "x"),
                y = context.y + number(context, "y"),
                width = number(context, "width"),
                height = number(context, "height"),
                radius = number(context, "rx"),
            )
        require(2 * rectangle.radius <= minOf(rectangle.width, rectangle.height)) {
            "${context.file}: a <rect>'s rx must be at most half its shorter side."
        }
        return rectangle
    }

    private fun Element.line(context: Context): IconShape.Line {
        val d = getAttribute("d")
        val match = requireNotNull(curve.matchEntire(d)) { "${context.file}: the path \"$d\" isn't one M and one Q." }
        val width = context.paint["stroke-width"]?.toDoubleOrNull()
        require(width != null && context.paint["stroke-linecap"] == "round") {
            "${context.file}: the path \"$d\" must have a stroke-width and round ends."
        }
        val (from, control, to) =
            match.groupValues
                .drop(1)
                .map(String::toDouble)
                .chunked(2) { (x, y) -> context.x + x to context.y + y }
        return IconShape.Line(from, control, to, width)
    }

    private fun Element.number(
        context: Context,
        name: String,
    ): Double =
        requireNotNull(getAttribute(name).toDoubleOrNull()) { "${context.file}: <$tagName> has no number for $name." }
}

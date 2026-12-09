package app.dadsaga.heroart

import app.dadsaga.contractreplay.ContractNumbers.decimal
import app.dadsaga.contractreplay.requireString
import app.dadsaga.contractreplay.string
import app.dadsaga.designsystem.ShapePathElement
import app.dadsaga.designsystem.ShapePoint
import app.dadsaga.designsystem.ShapeRect
import app.dadsaga.heroart.art.ArtClip
import app.dadsaga.heroart.art.ArtColor
import app.dadsaga.heroart.art.ArtContent
import app.dadsaga.heroart.art.ArtEffect
import app.dadsaga.heroart.art.ArtFill
import app.dadsaga.heroart.art.ArtNode
import app.dadsaga.heroart.art.ArtPaint
import app.dadsaga.heroart.art.ArtRotation
import app.dadsaga.heroart.art.ArtScale
import app.dadsaga.heroart.art.ArtShape
import app.dadsaga.heroart.art.ArtSize
import app.dadsaga.heroart.art.ArtStroke
import app.dadsaga.heroart.art.ArtVector
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The hero art's goldens read back into the model (`contract/README.md`, "Hero art"): each field's small grammar, the
 * numbers as Swift's decimal text read to their bits, the names as Swift's case names. Kotlin never writes the
 * grammar, so the two platforms' ways of writing a number never meet.
 */
internal object HeroArtContract {
    /** A Kotlin entry's Swift case name: `BURP_CLOTH_GOLD` is `burpClothGold`. */
    fun swiftName(entry: Enum<*>): String =
        entry.name
            .lowercase()
            .split('_')
            .mapIndexed { index, word -> if (index == 0) word else word.replaceFirstChar(Char::uppercaseChar) }
            .joinToString("")

    inline fun <reified E : Enum<E>> entry(swiftName: String): E =
        requireNotNull(enumValues<E>().singleOrNull { swiftName(it) == swiftName }) {
            "Not a case of ${E::class.simpleName}: $swiftName"
        }

    fun numbers(
        text: String,
        count: Int,
    ): List<Double> =
        text.split(' ').map(::decimal).also { require(it.size == count) { "Not $count numbers: \"$text\"" } }

    /** A node's fields: each a string but `effects` and `children`. A field the grammar lacks fails the replay. */
    private val nodeFields =
        setOf(
            "part",
            "size",
            "offset",
            "rotation",
            "scale",
            "shape",
            "fill",
            "stroke",
            "strokeBorder",
            "clip",
            "opacity",
            "effects",
            "symbol",
            "text",
            "children",
        )

    /** The object's keys are exactly [keys], each a string, so a field iOS adds can't pass unread. */
    fun requireStrings(
        json: JsonObject,
        keys: Set<String>,
    ) {
        require(json.keys == keys) { "Fields ${json.keys}, not $keys" }
        require(json.values.all { it is JsonPrimitive && it.isString }) { "Not all strings: $json" }
    }

    fun node(json: JsonObject): ArtNode {
        require(json.keys.all { it in nodeFields }) { "Fields the grammar lacks: ${json.keys - nodeFields}" }
        require(
            json.filterKeys { it != "effects" && it != "children" }.values.all { it is JsonPrimitive && it.isString },
        ) {
            "Not all strings: $json"
        }
        require(
            listOf("children", "symbol", "shape", "text").count { it in json } == 1,
        ) { "Not one kind of node: $json" }
        require(("shape" in json) == ("size" in json)) { "A shape without its size, or a size without a shape: $json" }
        val offset = json.string("offset")?.let { numbers(it, 2) }
        return ArtNode(
            part = json.requireString("part"),
            content = content(json),
            scale =
                json
                    .string(
                        "scale",
                    )?.let { numbers(it, 4) }
                    ?.let { ArtScale(it[0], it[1], ArtVector(it[2], it[3])) },
            rotation =
                json.string("rotation")?.let { numbers(it, 3) }?.let { ArtRotation(it[0], ArtVector(it[1], it[2])) },
            offset = offset?.let { ArtVector(it[0], it[1]) } ?: ArtVector.ZERO,
            opacity = json.string("opacity")?.let(::decimal) ?: 1.0,
            clip = json.string("clip")?.let(::clip),
            effects = json["effects"]?.jsonArray?.map { effect(it.jsonPrimitive.content) }.orEmpty(),
        )
    }

    private fun content(json: JsonObject): ArtContent {
        val children = json["children"]
        val symbol = json.string("symbol")
        val text = json.string("text")
        return when {
            children != null -> {
                ArtContent.Group(children.jsonArray.map { node(it.jsonObject) })
            }

            symbol != null -> {
                val words = symbol.split(' ')
                require(words.size == 3) { "Not a symbol: $symbol" }
                ArtContent.Symbol(words[0], decimal(words[1]), color(words[2]))
            }

            text != null -> {
                // `<text> <size> <colour>`: the text itself may hold spaces, the last two words can't.
                val words = text.split(' ')
                require(words.size >= 3) { "Not a text: $text" }
                ArtContent.Text(
                    words.dropLast(2).joinToString(" "),
                    decimal(words[words.size - 2]),
                    color(words.last()),
                )
            }

            else -> {
                val size = numbers(json.requireString("size"), 2)
                ArtContent.Shape(shape(json.requireString("shape")), ArtSize(size[0], size[1]), paint(json))
            }
        }
    }

    /** One of `fill`, `stroke` and `strokeBorder`. */
    private fun paint(json: JsonObject): ArtPaint =
        listOfNotNull(
            json.string("fill")?.let(::fill)?.let { ArtPaint.Fill(it) },
            json.string("stroke")?.let(::stroke)?.let { (color, stroke) -> ArtPaint.Stroke(color, stroke) },
            json.string("strokeBorder")?.let(::stroke)?.let { (color, stroke) -> ArtPaint.StrokeBorder(color, stroke) },
        ).single()

    private val shapesWithoutArguments =
        listOf(
            ArtShape.Rectangle,
            ArtShape.Capsule,
            ArtShape.Ellipse,
            ArtShape.Circle,
            ArtShape.Shield,
            ArtShape.CrestLetter,
            ArtShape.Sparkle,
        ).associateBy { it.toString().replaceFirstChar(Char::lowercaseChar) }

    fun shape(text: String): ArtShape {
        val words = text.split(' ')
        val arguments = words.drop(1).map(::decimal)
        shapesWithoutArguments[words.first()]?.let { shape ->
            require(arguments.isEmpty()) { "Not a shape: $text" }
            return shape
        }
        return when (words.first()) {
            "roundedRectangle" -> {
                ArtShape.RoundedRectangle(arguments.single())
            }

            "trapezoid" -> {
                ArtShape.Trapezoid(arguments.single())
            }

            "mouth" -> {
                ArtShape.Mouth(arguments.single())
            }

            "ellipseArc" -> {
                require(arguments.size == 2) { "Not a shape: $text" }
                ArtShape.EllipseArc(arguments[0], arguments[1])
            }

            "unevenRoundedRectangle" -> {
                require(arguments.size == 4) { "Not a shape: $text" }
                ArtShape.UnevenRoundedRectangle(arguments[0], arguments[1], arguments[2], arguments[3])
            }

            else -> {
                error("Not a shape: $text")
            }
        }
    }

    /**
     * `ink.<token>`, `skin.<tone>.base|shade`, `hair.<colour>`, `clothes.<stage>.base|shade` or `text.secondary`, with
     * `@<opacity>` unless 1.
     */
    fun color(text: String): ArtColor {
        val (name, opacity) = text.split('@').let { it[0] to it.getOrNull(1)?.let(::decimal) }
        val words = name.split('.')
        val ref =
            when (words.first()) {
                "ink" -> ArtColor.Ref.Ink(entry(words[1]))
                "skin" -> ArtColor.Ref.Skin(entry(words[1]), entry(words[2]))
                "hair" -> ArtColor.Ref.Hair(entry(words[1]))
                "clothes" -> ArtColor.Ref.Clothes(entry(words[1]), entry(words[2]))
                "text" -> ArtColor.Ref.TextSecondary.also { require(name == "text.secondary") { name } }
                else -> error("Not a colour: $text")
            }
        val parts =
            when (ref) {
                is ArtColor.Ref.Skin, is ArtColor.Ref.Clothes -> 3
                else -> 2
            }
        require(words.size == parts) { "Not a colour: $text" }
        return ArtColor(ref, opacity ?: 1.0)
    }

    /** One colour, or a gradient's top and bottom colours. */
    private fun fill(text: String): ArtFill {
        val colors = text.split(' ').map(::color)
        return when (colors.size) {
            1 -> ArtFill.Solid(colors.single())
            2 -> ArtFill.Gradient(colors[0], colors[1])
            else -> error("Not a fill: $text")
        }
    }

    /** `<colour> <width>`, then the cap and the join unless both are butt and miter, then `dash` and its lengths. */
    private fun stroke(text: String): Pair<ArtColor, ArtStroke> {
        val all = text.split(' ')
        val dashAt = all.indexOf("dash")
        val words = if (dashAt < 0) all else all.take(dashAt)
        val dash = if (dashAt < 0) emptyList() else all.drop(dashAt + 1).map(::decimal)
        require(words.size == 2 || words.size == 4) { "Not a stroke: $text" }
        require(dashAt < 0 || dash.isNotEmpty()) { "A dash without lengths: $text" }
        val stroke =
            if (words.size == 4) {
                ArtStroke(decimal(words[1]), entry(words[2]), entry(words[3]), dash)
            } else {
                ArtStroke(decimal(words[1]), dash = dash)
            }
        return color(words[0]) to stroke
    }

    private fun clip(text: String): ArtClip =
        if (text.startsWith("rect ")) {
            val rect = rect(text.removePrefix("rect "))
            ArtClip.Rect(rect.x, rect.y, rect.width, rect.height)
        } else {
            ArtClip.Shape(shape(text))
        }

    private fun effect(text: String): ArtEffect {
        val words = text.split(' ')
        require(words.size == 3) { "Not an effect: $text" }
        return when (words[0]) {
            "outline" -> ArtEffect.Outline(decimal(words[1]), color(words[2]))
            "glow" -> ArtEffect.Glow(color(words[1]), decimal(words[2]))
            else -> error("Not an effect: $text")
        }
    }

    fun rect(text: String): ShapeRect {
        val numbers = numbers(text, 4)
        return ShapeRect(numbers[0], numbers[1], numbers[2], numbers[3])
    }

    /** `move x y`, `line x y`, `quad <to> <control>`, `cubic <to> <control 1> <control 2>`, `close`. */
    fun pathElement(text: String): ShapePathElement {
        val words = text.split(' ')
        require(words.size % 2 == 1) { "Not a path element: $text" }
        val points =
            words
                .drop(1)
                .map(::decimal)
                .chunked(2)
                .map { ShapePoint(it[0], it[1]) }
        val element =
            when (words.first()) {
                "move" -> ShapePathElement.Move(points[0])
                "line" -> ShapePathElement.Line(points[0])
                "quad" -> ShapePathElement.Quad(end = points[0], control = points[1])
                "cubic" -> ShapePathElement.Cubic(end = points[0], control1 = points[1], control2 = points[2])
                "close" -> ShapePathElement.Close
                else -> error("Not a path element: $text")
            }
        val takes =
            when (element) {
                ShapePathElement.Close -> 0
                is ShapePathElement.Quad -> 2
                is ShapePathElement.Cubic -> 3
                else -> 1
            }
        require(points.size == takes && words.size == 1 + 2 * takes) { "Not a path element: $text" }
        return element
    }

    /**
     * Identity transforms dropped, as the golden leaves them out: an offset of 0 (±0 alike), a rotation of 0 degrees
     * and a scale of 1 × 1 whatever their pivots.
     */
    fun normalised(node: ArtNode): ArtNode =
        node.copy(
            content =
                (node.content as? ArtContent.Group)?.let { ArtContent.Group(it.children.map(::normalised)) }
                    ?: node.content,
            scale = node.scale?.takeUnless { it.x == 1.0 && it.y == 1.0 },
            rotation = node.rotation?.takeUnless { it.degrees == 0.0 },
            offset = node.offset.takeUnless { it.x == 0.0 && it.y == 0.0 } ?: ArtVector.ZERO,
        )

    /**
     * The first part where [built] isn't [recorded], by its path (`body › arm.right › hand: rotation …`), or `null`.
     * Numbers compare by bits, as data classes compare their `Double`s.
     */
    fun firstDifference(
        recorded: ArtNode,
        built: ArtNode,
        path: String = recorded.part,
    ): String? {
        val fields =
            listOf<Pair<String, (ArtNode) -> Any?>>(
                "part" to { it.part },
                "scale" to { it.scale },
                "rotation" to { it.rotation },
                "offset" to { it.offset },
                "opacity" to { it.opacity },
                "clip" to { it.clip },
                "effects" to { it.effects },
                "content" to { node -> node.content.takeUnless { it is ArtContent.Group } },
                "children" to { node -> node.children.map { it.part } },
            )
        fields.firstOrNull { (_, field) -> field(recorded) != field(built) }?.let { (name, field) ->
            return "$path: $name recorded as ${field(recorded)}, built as ${field(built)}"
        }
        return recorded.children.zip(built.children).firstNotNullOfOrNull { (child, builtChild) ->
            firstDifference(child, builtChild, "$path › ${child.part}")
        }
    }
}

package app.dadsaga.buildlogic

import groovy.json.JsonException
import groovy.json.JsonSlurper

/** One value of `contract/design-tokens.json` (ADR-0086). */
sealed interface DesignToken {
    /** An opaque sRGB colour, the same in light and dark. */
    data class Color(
        val rgb: Int,
    ) : DesignToken

    data class Pair(
        val light: Int,
        val dark: Int,
    ) : DesignToken

    /** Exactly the double whose bits the file writes. */
    data class Fraction(
        val value: Double,
    ) : DesignToken

    /** Whole points, which Android draws as dp. */
    data class Points(
        val value: Int,
    ) : DesignToken

    /** SwiftUI's names: a missing weight or design is the style's own. */
    data class Font(
        val textStyle: String,
        val weight: String?,
        val design: String?,
    ) : DesignToken
}

/**
 * A group of the file, generated as one Kotlin object. Members are sorted by name; [all] names the members also listed
 * in the object's `all` map (the tints).
 */
data class DesignTokenGroup(
    val objectName: String,
    val members: Map<String, DesignToken>,
    val all: Set<String> = emptySet(),
)

/** Reads `contract/design-tokens.json` against its formats (`contract/README.md`, "Design tokens"). */
object DesignTokensReader {
    const val PATH = "contract/design-tokens.json"

    enum class Kind { COLOR, PAIR, FRACTION, POINTS, FONT }

    /**
     * A group in the file: an open one is any names of one [Kind]; a fixed one is exactly [fields], plus, when [open]
     * is set, the object under that key, any names of its kind (the tints' colours).
     */
    private data class Shape(
        val objectName: String,
        val kind: Kind? = null,
        val fields: Map<String, Kind> = emptyMap(),
        val open: kotlin.Pair<String, Kind>? = null,
    )

    /** The file's groups, in the order they are generated. */
    private val shapes =
        linkedMapOf(
            "filmInk" to
                Shape(
                    "DSFilmInk",
                    fields =
                        mapOf(
                            "boss" to Kind.COLOR,
                            "ground" to Kind.COLOR,
                            "legendary" to Kind.COLOR,
                            "scrim" to Kind.COLOR,
                            "scrimOpacity" to Kind.FRACTION,
                            "secondaryText" to Kind.COLOR,
                            "shadowOpacity" to Kind.FRACTION,
                            "text" to Kind.COLOR,
                        ),
                ),
            // The film's type, spacing and margins as parts of its frame (ADR-0086 §3, ADR-0122 §4).
            "filmLayout" to
                Shape(
                    "DSFilmLayout",
                    fields =
                        listOf(
                            "bodySize",
                            "captionSize",
                            "emojiSize",
                            "headlineSize",
                            "spacing",
                            "tallBottom",
                            "tallSide",
                            "tallTop",
                            "titleSize",
                            "wideMargin",
                        ).associateWith { Kind.FRACTION },
                ),
            "font" to Shape("DSFont", kind = Kind.FONT),
            "ground" to Shape("DSGround", kind = Kind.PAIR),
            "heroInk" to Shape("DSHeroInk", kind = Kind.PAIR),
            "photoLabel" to
                Shape(
                    "DSPhotoLabel",
                    fields = mapOf("ground" to Kind.COLOR, "groundOpacity" to Kind.FRACTION, "text" to Kind.COLOR),
                ),
            "radius" to Shape("DSRadius", kind = Kind.POINTS),
            "spacing" to Shape("DSSpacing", kind = Kind.POINTS),
            "text" to Shape("DSText", kind = Kind.PAIR),
            "tint" to
                Shape(
                    "DSTint",
                    fields =
                        mapOf(
                            "ghostOpacity" to Kind.FRACTION,
                            "onTint" to Kind.PAIR,
                            "washOpacity" to Kind.FRACTION,
                        ),
                    open = "colors" to Kind.PAIR,
                ),
        )

    val textStyles =
        setOf(
            "largeTitle",
            "title",
            "title2",
            "title3",
            "headline",
            "subheadline",
            "body",
            "callout",
            "footnote",
            "caption",
            "caption2",
        )
    val weights = listOf("ultraLight", "thin", "light", "regular", "medium", "semibold", "bold", "heavy", "black")
    val designs = setOf("default", "serif", "rounded", "monospaced")

    private val nameFormat = Regex("[a-z][A-Za-z0-9]*")
    private val colorFormat = Regex("#[0-9A-F]{6}")
    private val fractionFormat = Regex("[0-9a-f]{16}")
    private const val HEX = 16

    /** Every group, or every way the file breaks its formats, all at once. */
    data class Reading(
        val groups: List<DesignTokenGroup>,
        val violations: List<String>,
    )

    fun read(json: String): Reading {
        val root =
            try {
                JsonSlurper().parseText(json) as? Map<*, *>
            } catch (_: JsonException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } ?: return Reading(emptyList(), listOf("$PATH must be a JSON object."))
        val violations = mutableListOf<String>()
        val keys = root.keys.map { it.toString() }.toSet()
        (shapes.keys - keys).forEach { violations += "$PATH has no \"$it\" group." }
        (keys - shapes.keys).forEach { violations += "$PATH: \"$it\" isn't a group the generator knows (ADR-0086)." }
        val groups =
            shapes
                .filterKeys { it in root }
                .mapNotNull { (key, shape) -> group(key, shape, root[key], violations) }
        return Reading(groups.takeIf { violations.isEmpty() }.orEmpty(), violations)
    }

    private fun group(
        key: String,
        shape: Shape,
        value: Any?,
        violations: MutableList<String>,
    ): DesignTokenGroup? =
        objectAt(key, value, violations)?.let { map ->
            if (shape.kind != null) {
                DesignTokenGroup(shape.objectName, open(key, shape.kind, map, violations))
            } else {
                fixed(key, shape, map, violations)
            }
        }

    private fun fixed(
        key: String,
        shape: Shape,
        map: Map<*, *>,
        violations: MutableList<String>,
    ): DesignTokenGroup {
        val expected = shape.fields.keys + listOfNotNull(shape.open?.first)
        val names = map.keys.map { it.toString() }.toSet()
        (expected - names).forEach { violations += "$PATH: \"$key\" has no \"$it\"." }
        (names - expected).forEach { violations += "$PATH: \"$key.$it\" isn't a field the generator knows (ADR-0086)." }
        val fields =
            shape.fields
                .filterKeys { it in map }
                .mapNotNull { (field, kind) -> token("$key.$field", kind, map[field], violations)?.let { field to it } }
        // A missing open object was named above; a null one is refused as not an object.
        val opened =
            shape.open
                ?.takeIf { (field) -> field in map }
                ?.let { (field, kind) ->
                    objectAt("$key.$field", map[field], violations)?.let { open("$key.$field", kind, it, violations) }
                }.orEmpty()
        opened.keys
            .filter { it in shape.fields || it == "all" }
            .forEach {
                violations +=
                    "$PATH: \"$key.${shape.open?.first}.$it\" would be a second $it in ${shape.objectName}."
            }
        return DesignTokenGroup(shape.objectName, fields.toMap() + opened, opened.keys)
    }

    private fun objectAt(
        path: String,
        value: Any?,
        violations: MutableList<String>,
    ): Map<*, *>? = (value as? Map<*, *>).also { if (it == null) violations += "$PATH: \"$path\" must be an object." }

    private fun open(
        path: String,
        kind: Kind,
        map: Map<*, *>,
        violations: MutableList<String>,
    ): Map<String, DesignToken> =
        map.entries
            .mapNotNull { (name, value) ->
                val text = name.toString()
                if (!nameFormat.matches(text) || text in KotlinNames.reserved) {
                    violations += "$PATH: \"$path.$text\" must be [a-z][A-Za-z0-9]* and not a keyword."
                    return@mapNotNull null
                }
                token("$path.$text", kind, value, violations)?.let { text to it }
            }.toMap()

    private fun token(
        path: String,
        kind: Kind,
        value: Any?,
        violations: MutableList<String>,
    ): DesignToken? {
        val token =
            when (kind) {
                Kind.COLOR -> color(value)?.let { DesignToken.Color(it) }
                Kind.PAIR -> pair(value)
                Kind.FRACTION -> fraction(value)?.let { DesignToken.Fraction(it) }
                Kind.POINTS -> (value as? Int)?.takeIf { it >= 0 }?.let { DesignToken.Points(it) }
                Kind.FONT -> font(value)
            }
        if (token == null) violations += "$PATH: \"$path\" must be ${description(kind)}, not ${value ?: "null"}."
        return token
    }

    private fun description(kind: Kind) =
        when (kind) {
            Kind.COLOR -> "#RRGGBB, six uppercase hex digits"
            Kind.PAIR -> "exactly {light, dark}, each #RRGGBB"
            Kind.FRACTION -> "the 16 lowercase hex digits of a double in [0, 1]"
            Kind.POINTS -> "a whole number of points, 0 or more"
            Kind.FONT -> "{textStyle, weight?, design?} in SwiftUI's names"
        }

    private fun color(value: Any?): Int? = (value as? String)?.takeIf(colorFormat::matches)?.drop(1)?.toInt(HEX)

    private fun pair(value: Any?): DesignToken.Pair? {
        val map = (value as? Map<*, *>)?.takeIf { it.keys.map(Any?::toString).toSet() == setOf("light", "dark") }
        val light = color(map?.get("light"))
        val dark = color(map?.get("dark"))
        return if (light != null && dark != null) DesignToken.Pair(light, dark) else null
    }

    private fun fraction(value: Any?): Double? {
        val text = (value as? String)?.takeIf(fractionFormat::matches) ?: return null
        // A set sign bit is refused, so -0.0 is too.
        val bits = text.toULong(HEX).toLong()
        return Double.fromBits(bits).takeIf { bits >= 0 && it <= 1.0 }
    }

    private fun font(value: Any?): DesignToken.Font? {
        val map =
            (value as? Map<*, *>)?.takeIf {
                setOf("textStyle", "weight", "design").containsAll(it.keys.map(Any?::toString))
            }
        val textStyle = (map?.get("textStyle") as? String)?.takeIf { it in textStyles }
        val weight = map?.get("weight")
        val design = map?.get("design")
        // A key written as null is refused: a missing key is the style's own.
        val known =
            (map?.containsKey("weight") != true || weight in weights) &&
                (map?.containsKey("design") != true || design in designs)
        return if (textStyle != null &&
            known
        ) {
            DesignToken.Font(textStyle, weight as String?, design as String?)
        } else {
            null
        }
    }
}

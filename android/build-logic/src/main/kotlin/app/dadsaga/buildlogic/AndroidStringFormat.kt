package app.dadsaga.buildlogic

/** What a Swift call site interpolates at a position: `%@` a text, `%lld` a number. */
enum class FormatArgument { TEXT, NUMBER }

/** A value converted to Android's form; [literalPercent] when it holds a `%%` (ADR-0085 §5). */
data class ConvertedFormat(
    val text: String,
    val literalPercent: Boolean,
)

/**
 * The catalogs' specifiers, `%@` and `%lld`, sequential or positional, and `%%` (ADR-0027 §3), turned into Java's
 * Formatter's, which `Resources.getString` and `getQuantityString` use: always positional, so a reordered Greek
 * stays right and aapt2 never meets several non-positional substitutions in one string (ADR-0085 §5).
 */
object FormatSpecifiers {
    private val specifier = Regex("""%(?:%|(?:([1-9][0-9]*)\$)?(@|lld))""")
    private const val ONLY = "the catalogs use %@ and %lld only (ADR-0027 §3)"

    private sealed interface Token {
        data class Literal(
            val text: String,
        ) : Token

        data object Percent : Token

        data class Argument(
            val position: Int?,
            val type: FormatArgument,
        ) : Token
    }

    /** The arguments by position, from the key: the types the Swift call site interpolates. Or why it can't be read. */
    fun signature(key: String): Result<List<FormatArgument>> =
        tokens(key).mapCatching { tokens ->
            val positioned = positioned(tokens.filterIsInstance<Token.Argument>()).getOrThrow()
            val size = positioned.keys.maxOrNull() ?: 0
            (1..size).map { positioned[it] ?: throw IllegalArgumentException("argument $it is never used") }
        }

    /** [value] in Android's form, after checking each argument against [signature]; a value may leave one out. */
    fun androidForm(
        value: String,
        signature: List<FormatArgument>,
    ): Result<ConvertedFormat> =
        tokens(value).mapCatching { tokens ->
            val positioned = positioned(tokens.filterIsInstance<Token.Argument>()).getOrThrow()
            positioned.forEach { (position, type) ->
                require(signature.getOrNull(position - 1) == type) {
                    "argument $position is ${type.specifier()}, but the key has ${signature.getOrNull(
                        position - 1,
                    )?.specifier()}"
                }
            }
            var sequential = 0
            val text =
                tokens.joinToString("") { token ->
                    when (token) {
                        is Token.Literal -> {
                            token.text
                        }

                        Token.Percent -> {
                            if (signature.isEmpty()) "%" else "%%"
                        }

                        is Token.Argument -> {
                            val position = token.position ?: ++sequential
                            "%$position\$" + if (token.type == FormatArgument.TEXT) "s" else "d"
                        }
                    }
                }
            ConvertedFormat(text, Token.Percent in tokens)
        }

    private fun FormatArgument.specifier() = if (this == FormatArgument.TEXT) "%@" else "%lld"

    private fun tokens(text: String): Result<List<Token>> =
        runCatching {
            val tokens = mutableListOf<Token>()
            var index = 0
            while (index < text.length) {
                val percent = text.indexOf('%', index)
                if (percent < 0) {
                    tokens += Token.Literal(text.substring(index))
                    break
                }
                if (percent > index) tokens += Token.Literal(text.substring(index, percent))
                val match =
                    specifier.matchAt(text, percent)
                        ?: throw IllegalArgumentException("\"${text.substring(percent).take(SHOWN)}…\": $ONLY")
                tokens += token(match)
                index = match.range.last + 1
            }
            tokens
        }

    private fun token(match: MatchResult): Token {
        if (match.value == "%%") return Token.Percent
        val type = if (match.groupValues[2] == "@") FormatArgument.TEXT else FormatArgument.NUMBER
        return Token.Argument(match.groupValues[1].toIntOrNull(), type)
    }

    private fun positioned(arguments: List<Token.Argument>): Result<Map<Int, FormatArgument>> =
        runCatching {
            val explicit = arguments.count { it.position != null }
            require(explicit == 0 || explicit == arguments.size) { "sequential and positional arguments are mixed" }
            val result = mutableMapOf<Int, FormatArgument>()
            arguments.forEachIndexed { index, argument ->
                val position = argument.position ?: (index + 1)
                val earlier = result.put(position, argument.type)
                require(earlier == null || earlier == argument.type) { "argument $position has two types" }
            }
            result
        }

    private const val SHOWN = 6
}

/**
 * Android's escaping, then XML's (ADR-0085 §5). Android unescapes a value after it parses the XML, and collapses and
 * trims runs of U+0020, escaped as `\u0020` or not: a value whose spaces lead, trail or touch is written inside `"…"`,
 * where aapt2 keeps them. Any other whitespace is written as `\uXXXX`, which aapt2 keeps.
 */
object AndroidStringEscaping {
    private const val SPACE = ' '
    private val escapes = mapOf('\\' to "\\\\", '"' to "\\\"", '\'' to "\\'", '\n' to "\\n", '\t' to "\\t")

    fun escaped(text: String): Result<String> =
        runCatching {
            val out = StringBuilder()
            text.forEachIndexed { index, character -> out.append(androidEscape(index, character)) }
            val kept = if (spacesCollapse(text)) "\"$out\"" else out.toString()
            xmlEscape(kept)
        }

    private fun androidEscape(
        index: Int,
        character: Char,
    ): String =
        escapes[character] ?: when {
            (character == '@' || character == '?') && index == 0 -> {
                "\\$character"
            }

            character == SPACE -> {
                " "
            }

            Character.isISOControl(character) -> {
                throw IllegalArgumentException("a control character, ${unicode(character)}, can't be written")
            }

            Character.isWhitespace(character) || Character.isSpaceChar(character) -> {
                unicode(character)
            }

            else -> {
                character.toString()
            }
        }

    /** Spaces that lead, trail or touch would collapse outside quotes. */
    private fun spacesCollapse(text: String): Boolean =
        text.startsWith(SPACE) || text.endsWith(SPACE) || "$SPACE$SPACE" in text

    private fun unicode(character: Char) = "\\u%04X".format(character.code)

    private fun xmlEscape(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}

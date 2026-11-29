package app.dadsaga.application

import app.dadsaga.domain.uuidOrNull
import app.dadsaga.domain.uuidString
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.UUID

/**
 * A place in the app that something outside it can open, such as the home-screen widget or the weekly note
 * (ADR-0023). Opening a link only shows a screen; it never records anything.
 *
 * Written and read as the Swift core's `URLComponents` does, byte for byte (contract/README.md, "Links"): by RFC 3986,
 * each part decoded after the URL is split. Never `java.net.URI` (RFC 2396, which decodes the query before splitting
 * it), `URLDecoder` (a `+` as a space) or `UUID.fromString` alone.
 */
sealed interface AppLink {
    val childID: UUID

    /** The Adventure tab with this child and this quest's sheet open. */
    data class Quest(
        val id: String,
        override val childID: UUID,
    ) : AppLink

    /** This child's legendary moment. */
    data class Moment(
        val eventID: UUID,
        override val childID: UUID,
    ) : AppLink

    /** The Adventure tab with this child selected. */
    data class Child(
        override val childID: UUID,
    ) : AppLink

    val url: String
        get() =
            when (this) {
                is Quest -> "$SCHEME://quest/${encoded(id)}?child=${childID.uuidString}"
                is Moment -> "$SCHEME://moment/${eventID.uuidString}?child=${childID.uuidString}"
                is Child -> "$SCHEME://child/${childID.uuidString}"
            }

    companion object {
        const val SCHEME = "dadsaga"

        /** RFC 3986, Appendix B: scheme, authority, path, query and fragment. */
        private val PARTS = Regex("""^(([^:/?#]+):)?(//([^/?#]*))?([^?#]*)(\?([^#]*))?(#(.*))?""")

        /** What Swift's path setter leaves as it is; every other UTF-8 byte is written `%XX`, uppercase. */
        private const val LITERAL = "!$&'()*+,-./:;=@_~"

        /** `null` for anything that is not exactly one of the links above. */
        fun of(url: String): AppLink? {
            val parts = Parts.of(url) ?: return null
            val value = parts.segments.singleOrNull()
            return when {
                value == null -> null
                parts.host == "quest" -> parts.child?.let { Quest(value, it) }
                parts.host == "moment" -> uuidOrNull(value)?.let { eventID -> parts.child?.let { Moment(eventID, it) } }
                parts.host == "child" -> uuidOrNull(value)?.let { Child(it) }
                else -> null
            }
        }

        /** What `URLComponents` gives of a `dadsaga` URL: the host, the path's non-empty parts and the `child` id. */
        private class Parts(
            val host: String,
            val segments: List<String>,
            val child: UUID?,
        ) {
            companion object {
                private const val SCHEME_GROUP = 2
                private const val AUTHORITY_GROUP = 4
                private const val PATH_GROUP = 5
                private const val QUERY_GROUP = 7

                fun of(url: String): Parts? {
                    val match = PARTS.find(url)?.takeIf { it.groupValues[SCHEME_GROUP] == SCHEME }
                    val authority = match?.groups?.get(AUTHORITY_GROUP)?.value
                    val host = authority?.let { decoded(hostOf(it)) }
                    val path = match?.let { decoded(it.groupValues[PATH_GROUP]) }
                    if (host == null || path == null) return null
                    val child = match.groups[QUERY_GROUP]?.value?.let(::childOf)
                    return Parts(host, path.split('/').filter { it.isNotEmpty() }, child)
                }
            }
        }

        /** The authority without the user before its last `@` and without a `:` and port at its end. */
        private fun hostOf(authority: String): String {
            val host = authority.substringAfterLast('@')
            val colon = host.lastIndexOf(':')
            return if (colon >= 0 &&
                host.substring(colon + 1).all { it in '0'..'9' }
            ) {
                host.substring(0, colon)
            } else {
                host
            }
        }

        /** The first query item named `child`, its value read as an id; an item with no `=` has no value. */
        private fun childOf(query: String): UUID? =
            query
                .split('&')
                .firstOrNull { decoded(it.substringBefore('=')) == "child" }
                ?.takeIf { it.contains('=') }
                ?.let { decoded(it.substringAfter('=')) }
                ?.let(::uuidOrNull)

        /** Each `%XX` as a byte, the whole read as UTF-8; `null` for bytes that aren't UTF-8 or a bad escape. */
        private fun decoded(text: String): String? {
            val bytes = ByteArrayOutputStream()
            var index = 0
            while (index < text.length) {
                val char = text[index]
                if (char == '%') {
                    val digits = text.substring(index + 1, minOf(index + ESCAPE, text.length))
                    if (digits.length != 2 || !digits.all { it.uppercaseChar() in HEX }) return null
                    bytes.write(digits.toInt(HEX_RADIX))
                    index += ESCAPE
                } else {
                    // By code point, so a character outside the BMP keeps both halves.
                    val end = index + Character.charCount(text.codePointAt(index))
                    bytes.writeBytes(text.substring(index, end).toByteArray(Charsets.UTF_8))
                    index = end
                }
            }
            val decoder =
                Charsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
            return try {
                decoder.decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
            } catch (_: CharacterCodingException) {
                null
            }
        }

        private fun encoded(text: String): String =
            buildString {
                for (byte in text.toByteArray(Charsets.UTF_8)) {
                    val char = (byte.toInt() and BYTE).toChar()
                    if (char.isAsciiLetterOrDigit() || char in LITERAL) {
                        append(char)
                    } else {
                        append('%').append(HEX[char.code shr NIBBLE]).append(HEX[char.code and LOW_NIBBLE])
                    }
                }
            }

        private fun Char.isAsciiLetterOrDigit(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

        private const val HEX = "0123456789ABCDEF"
        private const val HEX_RADIX = 16
        private const val ESCAPE = 3
        private const val BYTE = 0xFF
        private const val NIBBLE = 4
        private const val LOW_NIBBLE = 0x0F
    }
}

package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class AndroidStringEscapingTests {
    /**
     * How Android reads a value back, written from its string-resource page as a reference: XML first, then the
     * backslash escapes, and every run of whitespace not escaped collapses to one space, trimmed at both ends. An
     * unescaped quote would start a quoted run, which the escaper never writes.
     */
    private fun androidRead(xml: String): String {
        require('<' !in xml && '>' !in xml) { "unescaped markup in $xml" }
        val text = xml.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
        val out = StringBuilder()
        val escaped = mutableListOf<Boolean>()
        var index = 0
        while (index < text.length) {
            val character = text[index]
            require(character != '"' && character != '\'') { "an unescaped quote in $xml" }
            if (character != '\\') {
                out.append(character)
                escaped += false
                index += 1
                continue
            }
            val next = text[index + 1]
            val (value, length) =
                when (next) {
                    'n' -> {
                        "\n" to 2
                    }

                    't' -> {
                        "\t" to 2
                    }

                    'u' -> {
                        text
                            .substring(index + 2, index + 6)
                            .toInt(16)
                            .toChar()
                            .toString() to 6
                    }

                    '\\', '\'', '"', '@', '?' -> {
                        next.toString() to 2
                    }

                    else -> {
                        error("an unknown escape \\$next in $xml")
                    }
                }
            out.append(value)
            escaped += true
            index += length
        }
        return collapsed(out.toString(), escaped)
    }

    private fun collapsed(
        text: String,
        escaped: List<Boolean>,
    ): String {
        val out = StringBuilder()
        var pendingSpace = false
        text.forEachIndexed { index, character ->
            if (!escaped[index] && character.isWhitespace()) {
                pendingSpace = out.isNotEmpty()
            } else {
                if (pendingSpace) out.append(' ')
                pendingSpace = false
                out.append(character)
            }
        }
        return out.toString()
    }

    private fun roundTrips(text: String) {
        val escaped = AndroidStringEscaping.escaped(text).getOrThrow()

        assertEquals(text, androidRead(escaped), escaped)
        if (text.startsWith("@") || text.startsWith("?")) assertTrue(escaped.startsWith("\\"), escaped)
    }

    @Test
    fun `given every value of the catalogs Android reads, when escaped and read back, then it is unchanged`() {
        val readings =
            StringCatalogId.entries.map { StringCatalogReader.read(it, File("../${it.path}").readText()) }
        val values = readings.flatMap { reading -> reading.entries.flatMap { listOf(it.key) + it.text.forms } }

        assertTrue(values.size > 500)
        values.forEach(::roundTrips)
    }

    @Test
    fun `given the characters Android or XML treat specially, when escaped and read back, then each is unchanged`() {
        listOf(
            "@x",
            "?x",
            "a@b?",
            "Couldn't",
            "say \"hi\"",
            "back\\slash",
            "two\nlines",
            "a\ttab",
            "two  spaces",
            " leading",
            "trailing ",
            "no break",
            "line separator",
            "<b>bold</b>",
            "&amp; already",
            "Hero & family",
            "emoji 🦸",
            "é",
        ).forEach(::roundTrips)
    }

    @Test
    fun `given markup, when escaped, then it is text, not styling`() {
        assertEquals("&lt;b&gt;x&lt;/b&gt; &amp; y", AndroidStringEscaping.escaped("<b>x</b> & y").getOrThrow())
    }

    @Test
    fun `given a control character, when escaped, then it fails`() {
        assertTrue(AndroidStringEscaping.escaped("a\u0007b").isFailure)
    }
}

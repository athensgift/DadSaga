package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class DesignTokensReaderTests {
    private val pair = """{"light": "#3755CD", "dark": "#6F90F5"}"""

    /** A file with every kind, as the Swift tests write one. Its parts can be replaced one at a time. */
    private fun tokens(
        filmInk: String =
            """
            {"boss": "#FB923C", "ground": "#14131C", "legendary": "#FBBF24", "scrim": "#000000",
             "scrimOpacity": "3feae147ae147ae1", "secondaryText": "#B9B7C6", "shadowOpacity": "3fe0000000000000",
             "text": "#FFFFFF"}
            """.trimIndent(),
        font: String =
            """
            {"body": {"textStyle": "body"},
             "title": {"design": "rounded", "textStyle": "title2", "weight": "bold"}}
            """.trimIndent(),
        ground: String = """{"background": {"light": "#F2F2F7", "dark": "#000000"}}""",
        photoLabel: String = label(),
        spacing: String = """{"xxs": 3, "m": 16}""",
        tintColors: String = """{"accent": $pair, "xp": {"light": "#046C4E", "dark": "#34D399"}}""",
        extra: String = "",
    ) = """
        {"filmInk": $filmInk, "filmLayout": $FILM_LAYOUT, "font": $font, "ground": $ground, "heroInk": {"gold": $pair},
         "photoLabel": $photoLabel, "radius": {"card": 22}, "spacing": $spacing, "text": {"primary": $pair},
         "tint": {"colors": $tintColors, "ghostOpacity": "3fe0000000000000", "onTint": $pair,
                  "washOpacity": "3fc3333333333333"}$extra}
        """.trimIndent()

    private fun group(
        reading: DesignTokensReader.Reading,
        name: String,
    ) = reading.groups.single { it.objectName == name }

    private fun violations(json: String): String {
        val reading = DesignTokensReader.read(json)
        assertTrue(reading.groups.isEmpty(), "a file that breaks its formats gives no groups")
        return reading.violations.joinToString("\n")
    }

    @Test
    fun `given a file with every kind, when read, then each value is the one written`() {
        val reading = DesignTokensReader.read(tokens())

        assertEquals(emptyList<String>(), reading.violations)
        assertEquals(DesignToken.Pair(0x046C4E, 0x34D399), group(reading, "DSTint").members["xp"])
        assertEquals(setOf("accent", "xp"), group(reading, "DSTint").all)
        assertEquals(DesignToken.Fraction(0.15), group(reading, "DSTint").members["washOpacity"])
        assertEquals(DesignToken.Color(0x000000), group(reading, "DSPhotoLabel").members["ground"])
        assertEquals(DesignToken.Fraction(0.84), group(reading, "DSFilmInk").members["scrimOpacity"])
        assertEquals(DesignToken.Fraction(0.15), group(reading, "DSFilmLayout").members["wideMargin"])
        assertEquals(DesignToken.Points(3), group(reading, "DSSpacing").members["xxs"])
        assertEquals(DesignToken.Font("body", null, null), group(reading, "DSFont").members["body"])
        assertEquals(DesignToken.Font("title2", "bold", "rounded"), group(reading, "DSFont").members["title"])
    }

    @Test
    fun `given the recorded contract, when read, then it breaks no format`() {
        val reading = DesignTokensReader.read(File("../../${DesignTokensReader.PATH}").readText())

        assertEquals(emptyList<String>(), reading.violations)
        assertEquals(10, reading.groups.size)
    }

    @Test
    fun `given a group missing or unknown, when read, then each is named`() {
        val missing = violations(tokens().replace(""""radius": {"card": 22}, """, ""))
        val unknown = violations(tokens(extra = """, "motion": {}"""))

        assertTrue(missing.contains("no \"radius\" group"), missing)
        assertTrue(unknown.contains("\"motion\" isn't a group"), unknown)
    }

    /** The photo label with its opacity written as given, and any more fields. */
    private fun label(
        opacity: String = "\"3fe3333333333333\"",
        more: String = "",
    ) = """{"ground": "#000000", "groundOpacity": $opacity, "text": "#FFFFFF"$more}"""

    @Test
    fun `given a fixed group with a field more or less, when read, then the field is named`() {
        val added = violations(tokens(photoLabel = label(more = """, "glow": "#FFFFFF"""")))
        val missing = violations(tokens(photoLabel = """{"ground": "#000000", "text": "#FFFFFF"}"""))

        assertTrue(added.contains("\"photoLabel.glow\" isn't a field"), added)
        assertTrue(missing.contains("\"photoLabel\" has no \"groundOpacity\""), missing)
    }

    @Test
    fun `given colours written otherwise, when read, then each is refused`() {
        for (written in listOf("#3755cd", "#FFF", "3755CD", "#3755CD0")) {
            val message = violations(tokens(ground = """{"background": {"light": "$written", "dark": "#000000"}}"""))
            assertTrue(message.contains("\"ground.background\" must be exactly {light, dark}"), message)
        }
        val third = """{"background": {"light": "#FFFFFF", "dark": "#000000", "high": "#000000"}}"""
        val message = violations(tokens(ground = third))
        assertTrue(message.contains("\"ground.background\""), message)
    }

    @Test
    fun `given fractions and points written otherwise, when read, then each is refused`() {
        // A decimal, 15 digits, and 2.0, outside [0, 1].
        for (opacity in listOf("0.6", "\"3fe333333333333\"", "\"4000000000000000\"")) {
            val message = violations(tokens(photoLabel = label(opacity)))
            assertTrue(message.contains("\"photoLabel.groundOpacity\""), message)
        }
        for (points in listOf("3.5", "-1")) {
            val message = violations(tokens(spacing = """{"m": $points}"""))
            assertTrue(message.contains("\"spacing.m\" must be a whole number"), message)
        }
    }

    @Test
    fun `given an unknown text style, weight or design, when read, then the font is refused`() {
        val fonts =
            listOf(
                """{"textStyle": "huge"}""",
                """{"textStyle": "body", "weight": "chunky"}""",
                """{"textStyle": "body", "design": "comic"}""",
                """{"textStyle": "body", "size": 17}""",
            )
        for (font in fonts) {
            val message = violations(tokens(font = """{"body": $font}"""))
            assertTrue(message.contains("\"font.body\""), message)
        }
    }

    @Test
    fun `given names Kotlin can't write, when read, then each is refused`() {
        val keyword = violations(tokens(spacing = """{"object": 3}"""))
        val upper = violations(tokens(spacing = """{"Large": 3}"""))
        val all = violations(tokens(tintColors = """{"all": $pair}"""))
        val second = violations(tokens(tintColors = """{"onTint": $pair}"""))

        assertTrue(keyword.contains("\"spacing.object\" must be"), keyword)
        assertTrue(upper.contains("\"spacing.Large\" must be"), upper)
        assertTrue(all.contains("\"tint.colors.all\" would be a second all"), all)
        assertTrue(second.contains("\"tint.colors.onTint\" would be a second onTint"), second)
    }

    @Test
    fun `given nulls where a group, a field, an object or a font's key belongs, when read, then each is refused`() {
        val group = violations(tokens().replace(""""radius": {"card": 22}""", """"radius": null"""))
        val field =
            violations(
                tokens(photoLabel = """{"ground": null, "groundOpacity": "3fe3333333333333", "text": "#FFFFFF"}"""),
            )
        val inner = violations(tokens(tintColors = "null"))
        val weight = violations(tokens(font = """{"body": {"textStyle": "body", "weight": null}}"""))

        assertTrue(group.contains("\"radius\" must be an object"), group)
        assertTrue(field.contains("\"photoLabel.ground\" must be"), field)
        assertTrue(inner.contains("\"tint.colors\" must be an object"), inner)
        assertTrue(weight.contains("\"font.body\""), weight)
    }

    @Test
    fun `given a negative zero fraction, when read, then it is refused`() {
        val message = violations(tokens(photoLabel = label("\"8000000000000000\"")))

        assertTrue(message.contains("\"photoLabel.groundOpacity\""), message)
    }

    @Test
    fun `given two broken tokens in two groups, when read, then both are reported`() {
        val reading = DesignTokensReader.read(tokens(spacing = """{"m": 3.5}""", photoLabel = label("0.6")))

        assertEquals(2, reading.violations.size, reading.violations.toString())
    }

    @Test
    fun `given text that isn't a JSON object, when read, then it is refused`() {
        for (json in listOf("", "[]", "{")) {
            assertEquals(
                listOf("${DesignTokensReader.PATH} must be a JSON object."),
                DesignTokensReader.read(json).violations,
            )
        }
    }

    private companion object {
        /** `filmLayout`'s ten fractions: 0.15 each. */
        val FILM_LAYOUT =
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
            ).joinToString(prefix = "{", postfix = "}") { "\"$it\": \"3fc3333333333333\"" }
    }
}

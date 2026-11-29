package app.dadsaga.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * What the readers take and refuse, value by value. The Swift core's `JSONDecoder` is the reference
 * (`contract/README.md`, `undecodable`): each line here was tried against it on 2026-11-29, except a key twice in one
 * object, which Swift reads and Android refuses on purpose.
 */
class StrictJsonTests {
    private fun source(json: String) = JsonResourceDataSource { json.byteInputStream(Charsets.UTF_8) }

    /** A curve file: the smallest reader with a string and a number. */
    private fun curves(json: String): List<SkillCurveDto> = source(json).decode("skills") { it.toSkillCurveDto() }

    private fun curve(halfGrownXP: String): Int =
        curves("""[{"skill": "care", "halfGrownXP": $halfGrownXP}]""").single().halfGrownXP

    /** A world file: the smallest reader with an optional boolean, optional numbers and an optional list. */
    private fun world(fields: String): WorldDto =
        source(
            """[{"id": "w", "order": 1, "title": {"el": "α", "en": "a"}, "tagline": {"el": "α", "en": "a"}$fields}]""",
        ).decode("worlds") { it.toWorldDto() }
            .single()

    private fun refused(read: () -> Any?) {
        assertEquals(ContentDataError.Undecodable("skills"), assertThrows<ContentDataError> { read() }.let(::named))
    }

    /** Both test files answer under one name here, so one assertion serves both. */
    private fun named(error: ContentDataError) =
        if (error is ContentDataError.Undecodable) error.copy(resource = "skills") else error

    @Test
    fun `given a whole number, when reading an int, then it is read, with a fraction of zero or an exponent too`() {
        assertEquals(31, curve("31"))
        assertEquals(31, curve("31.0"))
        assertEquals(31, curve("3.10e1"))
        assertEquals(100, curve("1E2"))
        assertEquals(0, curve("-0"))
        assertEquals(-5, curve("-5"))
    }

    @Test
    fun `given a quoted number, a fraction, a boolean or null, when reading an int, then the file is undecodable`() {
        for (value in listOf("\"31\"", "31.5", "0.5", "true", "null", "\"\"", "[31]", "{}")) {
            refused { curve(value) }
        }
    }

    @Test
    fun `given a number past Kotlin's Int, when reading an int, then the file is undecodable`() {
        assertEquals(Int.MAX_VALUE, curve("2147483647"))
        refused { curve("2147483648") }
    }

    @Test
    fun `given a number, a boolean or null, when reading a string, then the file is undecodable`() {
        for (value in listOf("1", "true", "null", "[\"care\"]")) {
            refused { curves("""[{"skill": $value, "halfGrownXP": 100}]""") }
        }
    }

    @Test
    fun `given true or false, when reading a boolean, then it is read, and a number or a quoted word is refused`() {
        assertEquals(true, world(""", "beforeBirth": true""").beforeBirth)
        assertEquals(false, world(""", "beforeBirth": false""").beforeBirth)
        for (value in listOf("1", "0", "\"true\"", "\"false\"", "TRUE", "[]")) {
            refused { world(""", "beforeBirth": $value""") }
        }
    }

    @Test
    fun `given an optional key missing or null, when reading, then it has no value`() {
        val absent = world("")
        val nulls = world(""", "formerIDs": null, "beforeBirth": null, "minAgeMonths": null, "maxAgeMonths": null""")

        assertEquals(absent, nulls)
        assertNull(absent.formerIDs)
        assertNull(absent.beforeBirth)
        assertNull(absent.minAgeMonths)
    }

    @Test
    fun `given an optional key of the wrong type, when reading, then the file is undecodable`() {
        refused { world(""", "minAgeMonths": "6"""") }
        refused { world(""", "formerIDs": "w-old"""") }
        refused { world(""", "formerIDs": [1]""") }
        refused { world(""", "formerIDs": [null]""") }
    }

    @Test
    fun `given a required key missing or null, when reading, then the file is undecodable`() {
        refused { curves("""[{"skill": "care"}]""") }
        refused { curves("""[{"halfGrownXP": 100}]""") }
        refused { curves("""[{"skill": null, "halfGrownXP": 100}]""") }
        refused {
            source(
                """[{"id": "w", "order": 1, "title": {"el": "α"}, "tagline": {"el": "α", "en": "a"}}]""",
            ).decode("skills") {
                it.toWorldDto()
            }
        }
        refused {
            source(
                """[{"id": "t", "order": 0, "minCards": 0, "minXP": 0, "name": {"el": "α", "en": "a"}}]""",
            ).decode("skills") {
                it.toDadTitleDto()
            }
        }
    }

    @Test
    fun `given a key no reader knows, when reading, then it is ignored, whatever it holds`() {
        val read = curves("""[{"skill": "care", "halfGrownXP": 100, "note": {"deep": [1, "x", null]}, "xp": "31"}]""")

        assertEquals(listOf(SkillCurveDto("care", 100)), read)
    }

    @Test
    fun `given text that isn't a list of objects, or isn't JSON, when reading, then the file is undecodable`() {
        for (json in listOf(
            "",
            "{}",
            "[1]",
            "[[]]",
            "null",
            "[{\"skill\": \"care\", \"halfGrownXP\": 100}",
            "not json",
        )) {
            refused { curves(json) }
        }
    }

    @Test
    fun `given a key no reader knows whose value isn't JSON, when reading, then the file is undecodable`() {
        for (value in listOf("abc", "TRUE", "01", "+1", ".5", "NaN", "'x'")) {
            refused { curves("""[{"skill": "care", "halfGrownXP": 100, "note": $value}]""") }
        }
    }

    @Test
    fun `given no file, when reading, then missingResource names it`() {
        val error =
            assertThrows<ContentDataError> { JsonResourceDataSource { null }.decode("skills") { it.toSkillCurveDto() } }

        assertEquals(ContentDataError.MissingResource("skills"), error)
    }

    @Test
    fun `given Greek text in UTF-8, when reading, then it is read as written`() {
        val world = world("")

        assertEquals("α", world.title.el)
    }

    @Test
    fun `given a key twice in one object, when reading, then it is refused, nested or escaped`() {
        refused { curves("""[{"skill": "care", "halfGrownXP": 1, "halfGrownXP": 2}]""") }
        refused { world(""", "ages": {"from": 0, "from": 1}""") }
        refused { curves("""[{"skill": "care", "halfGrownXP": 1, "a\"b": 1, "a\"b": 2}]""") }
        refused { curves("""[{"skill": "care", "halfGrownXP": 1, "\u0068alfGrownXP": 2}]""") }
    }

    @Test
    fun `given the same key in two objects, or a value that reads like a key, when reading, then it is read`() {
        assertEquals(
            listOf(1, 2),
            curves(
                """[{"skill": "care", "halfGrownXP": 1}, {"skill": "play", "halfGrownXP": 2}]""",
            ).map { it.halfGrownXP },
        )
        assertEquals("skill:", curves("""[{"skill": "skill:", "halfGrownXP": 1}]""").single().skill)
        assertEquals("a\"b", curves("""[{"skill": "a\"b", "a\"b": "skill", "halfGrownXP": 1}]""").single().skill)
    }
}

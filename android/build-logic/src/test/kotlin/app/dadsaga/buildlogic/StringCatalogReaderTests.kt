package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StringCatalogReaderTests {
    private fun unit(value: String) = """{"stringUnit": {"state": "translated", "value": ${json(value)}}}"""

    private fun json(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private fun plural(
        one: String,
        other: String,
    ) = """{"variations": {"plural": {"one": ${unit(one)}, "other": ${unit(other)}}}}"""

    private fun catalog(
        strings: String,
        sourceLanguage: String = "en",
        version: String = "1.0",
    ) = """{"sourceLanguage": "$sourceLanguage", "strings": {$strings}, "version": "$version"}"""

    private fun read(json: String) = StringCatalogReader.read(StringCatalogId.LOCALIZATION, json)

    private fun violation(json: String): String = read(json).violations.single()

    @Test
    fun `given a string and a plural, when read, then both are entries`() {
        val reading =
            read(
                catalog(
                    """
                    "Save": {"extractionState": "manual", "localizations": {"el": ${unit(
                        "Αποθήκευση",
                    )}, "en": ${unit("Save")}}},
                    "%lld quests": {"localizations": {"el": ${plural(
                        "%lld αποστολή",
                        "%lld αποστολές",
                    )}, "en": ${plural("%lld quest", "%lld quests")}}}
                    """,
                ),
            )

        assertEquals(emptyList<String>(), reading.violations)
        assertEquals(
            listOf(
                CatalogEntry(StringCatalogId.LOCALIZATION, "Save", CatalogText.Single("Αποθήκευση", "Save")),
                CatalogEntry(
                    StringCatalogId.LOCALIZATION,
                    "%lld quests",
                    CatalogText.Plural(
                        PluralForms("%lld αποστολή", "%lld αποστολές"),
                        PluralForms("%lld quest", "%lld quests"),
                    ),
                ),
            ),
            reading.entries,
        )
    }

    @Test
    fun `given an entry marked not to translate, when read, then it is skipped`() {
        val reading = read(catalog(""""%@": {"shouldTranslate": false}"""))

        assertEquals(emptyList<String>(), reading.violations)
        assertEquals(emptyList<CatalogEntry>(), reading.entries)
        assertEquals(setOf("%@"), reading.skipped)
    }

    @Test
    fun `given unknown metadata, when read, then it is ignored`() {
        val reading =
            read(
                catalog(
                    """"Save": {"comment": "a button", "newKey": 1, "localizations": {"el": ${unit(
                        "Α",
                    )}, "en": ${unit("Save")}}}""",
                ),
            )

        assertEquals(emptyList<String>(), reading.violations)
        assertEquals(1, reading.entries.size)
    }

    @Test
    fun `given a missing language, when read, then it is reported with the key and the language`() {
        val noGreek = violation(catalog(""""Save": {"localizations": {"en": ${unit("Save")}}}"""))
        val noEnglish = violation(catalog(""""Save": {"localizations": {"el": ${unit("Α")}}}"""))

        assertTrue(noGreek.contains("\"Save\" (el)"), noGreek)
        assertTrue(noEnglish.contains("\"Save\" (en)"), noEnglish)
        assertEquals(2, read(catalog(""""Save": {}""")).violations.size)
    }

    @Test
    fun `given an empty value, when read, then it is reported`() {
        assertTrue(
            violation(
                catalog(""""Save": {"localizations": {"el": ${unit("")}, "en": ${unit("Save")}}}"""),
            ).contains("(el)"),
        )
    }

    @Test
    fun `given plural categories other than one and other, when read, then each is reported`() {
        val zero =
            """{"variations": {"plural": {"zero": ${unit("none")}, "one": ${unit("one")}, "other": ${unit("%lld")}}}}"""
        val noOne = """{"variations": {"plural": {"other": ${unit("%lld")}}}}"""

        assertTrue(
            violation(
                catalog(""""%lld": {"localizations": {"el": ${plural("a", "b")}, "en": $zero}}"""),
            ).contains("zero"),
        )
        assertTrue(
            violation(
                catalog(""""%lld": {"localizations": {"el": $noOne, "en": ${plural("a", "b")}}}"""),
            ).contains("(el)"),
        )
    }

    @Test
    fun `given a device variation or a substitution, when read, then it is reported`() {
        val device = """{"variations": {"device": {"iphone": ${unit("a")}}}}"""
        val substitution = """{"stringUnit": {"value": "%#@n@"}, "substitutions": {}}"""

        assertTrue(
            violation(catalog(""""A": {"localizations": {"el": ${unit("a")}, "en": $device}}""")).contains("device"),
        )
        assertTrue(
            violation(
                catalog(""""A": {"localizations": {"el": ${unit("a")}, "en": $substitution}}"""),
            ).contains("substitutions"),
        )
    }

    @Test
    fun `given a plural in one language only, when read, then it is reported`() {
        assertTrue(
            violation(
                catalog(""""%lld": {"localizations": {"el": ${unit("a")}, "en": ${plural("a", "b")}}}"""),
            ).contains("one language"),
        )
    }

    @Test
    fun `given another source language or version, when read, then it is reported`() {
        assertTrue(violation(catalog("", sourceLanguage = "el")).contains("source language"))
        assertTrue(violation(catalog("", version = "1.1")).contains("1.1"))
        assertTrue(violation("not json").contains("not JSON"))
        assertTrue(violation("").contains("not JSON"))
    }

    @Test
    fun `given Android's catalog with a text not translated, when read, then it is reported, and a shared one isn't`() {
        val json =
            catalog(
                """"Save": {"localizations": {"el": {"stringUnit": {"state": "new", "value": "Α"}}, "en": ${unit(
                    "Save",
                )}}}""",
            )

        assertTrue(
            StringCatalogReader
                .read(StringCatalogId.ANDROID, json)
                .violations
                .single()
                .contains("new"),
        )
        assertEquals(emptyList<String>(), StringCatalogReader.read(StringCatalogId.LOCALIZATION, json).violations)
    }
}

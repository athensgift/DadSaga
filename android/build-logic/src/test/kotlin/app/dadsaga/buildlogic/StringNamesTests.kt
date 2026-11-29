package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StringNamesTests {
    private val localization = StringCatalogId.LOCALIZATION

    private fun entry(
        key: String,
        catalog: StringCatalogId = localization,
    ) = CatalogEntry(catalog, key, CatalogText.Single(key, key))

    private fun name(
        name: String,
        key: String,
        catalog: StringCatalogId = localization,
    ) = StringName(name, catalog, key)

    @Test
    fun `given a list of entries, when read, then each is a name`() {
        val (names, violations) =
            StringNames.read("""[{"name": "save", "catalog": "localization", "key": "Save"}]""")

        assertEquals(emptyList<String>(), violations)
        assertEquals(listOf(name("save", "Save")), names)
    }

    @Test
    fun `given malformed entries, when read, then each is reported`() {
        assertEquals(1, StringNames.read("""{"save": "Save"}""").second.size)
        assertEquals(1, StringNames.read("""[{"name": "save", "catalog": "ios", "key": "Save"}]""").second.size)
        assertEquals(1, StringNames.read("""[{"name": "save", "key": "Save"}]""").second.size)
        assertEquals(
            1,
            StringNames.read("""[{"name": "save", "catalog": "localization", "key": "Save", "note": 1}]""").second.size,
        )
    }

    @Test
    fun `given names that wouldn't compile, when checked, then each is reported`() {
        val names = listOf(name("Save", "a"), name("_save", "b"), name("new", "c"), name("x".repeat(81), "d"))

        assertEquals(4, StringNames.formatViolations(names.sortedBy { it.name }).size)
    }

    @Test
    fun `given an unsorted list, a repeated name or a key named twice, when checked, then each is reported`() {
        assertTrue(StringNames.formatViolations(listOf(name("b", "B"), name("a", "A"))).single().contains("sorted"))
        assertTrue(StringNames.formatViolations(listOf(name("a", "A"), name("a", "B"))).single().contains("twice"))
        assertTrue(
            StringNames.formatViolations(listOf(name("a", "A"), name("b", "A"))).single().contains("more than one"),
        )
    }

    @Test
    fun `given a key without a name, when checked, then the message gives the entry to add`() {
        val violation =
            StringNames.coverageViolations(
                emptyList(),
                listOf(entry("Couldn't save. Please try again.")),
                emptyMap(),
                emptySet(),
            )

        assertEquals(
            "no name for \"Couldn't save. Please try again.\" in ${localization.path}. Add " +
                "{\"name\": \"couldnt_save_please_try_again\", \"catalog\": \"localization\", " +
                "\"key\": \"Couldn't save. Please try again.\"} to android/strings/names.json; " +
                "a name never changes once given.",
            violation.single(),
        )
    }

    @Test
    fun `given a name whose key is gone, denied or skipped, when checked, then each says why`() {
        val gone =
            StringNames
                .coverageViolations(
                    listOf(name("old", "Old")),
                    emptyList(),
                    emptyMap(),
                    emptySet(),
                ).single()
        val denied =
            StringNames
                .coverageViolations(
                    listOf(name("open_settings", "Open iPhone Settings")),
                    emptyList(),
                    mapOf((localization to "Open iPhone Settings") to "iPhone"),
                    emptySet(),
                ).single()
        val skipped =
            StringNames
                .coverageViolations(
                    listOf(name("text", "%@", StringCatalogId.WIDGET)),
                    emptyList(),
                    emptyMap(),
                    setOf(StringCatalogId.WIDGET to "%@"),
                ).single()

        assertTrue(gone.contains("keep the name"), gone)
        assertTrue(denied.contains("says iPhone") && denied.contains("Android.xcstrings"), denied)
        assertTrue(skipped.contains("not to translate"), skipped)
    }

    @Test
    fun `given every entry named, when checked, then nothing is reported`() {
        assertEquals(
            emptyList<String>(),
            StringNames.coverageViolations(listOf(name("save", "Save")), listOf(entry("Save")), emptyMap(), emptySet()),
        )
    }

    @Test
    fun `given keys, when a name is suggested, then it is the key's first words in ASCII`() {
        assertEquals(
            "couldnt_save_please_try_again",
            StringNames.suggested(entry("Couldn't save. Please try again."), emptySet()),
        )
        assertEquals("bosses", StringNames.suggested(entry("%lld bosses"), emptySet()))
        assertEquals(
            "widget_show_photo",
            StringNames.suggested(entry("Show photo", StringCatalogId.WIDGET), emptySet()),
        )
        assertEquals("text", StringNames.suggested(entry("%@"), emptySet()))
        assertEquals("text_continue", StringNames.suggested(entry("Continue"), emptySet()))
        assertEquals("save_2", StringNames.suggested(entry("Save"), setOf("save")))
        assertEquals("save_3", StringNames.suggested(entry("Save"), setOf("save", "save_2")))
    }

    @Test
    fun `given names and unnamed entries, when suggestions are merged, then the list is sorted and reads back`() {
        val merged =
            StringNames.withSuggestions(
                listOf(name("zebra", "Zebra")),
                listOf(entry("Zebra"), entry("Apple pie")),
            )

        assertEquals(listOf("apple_pie", "zebra"), merged.map { it.name })
        assertEquals(merged to emptyList<String>(), StringNames.read(StringNames.json(merged)))
    }
}

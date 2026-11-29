package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class StringRulesTests {
    private fun single(
        key: String,
        el: String = key,
        en: String = key,
    ) = CatalogEntry(StringCatalogId.LOCALIZATION, key, CatalogText.Single(el, en))

    private fun android(text: String) = CatalogEntry(StringCatalogId.ANDROID, text, CatalogText.Single(text, text))

    @Test
    fun `given each Apple word, when it is in a key or a form, then it is found`() {
        StringRules.APPLE_WORDS.forEach { word ->
            assertEquals(word, StringRules.appleWord(single("Open $word now")), word)
            assertEquals(word, StringRules.appleWord(single("Open it", en = "Open $word's settings")), word)
            assertEquals(word, StringRules.appleWord(single("Open it", el = "Άνοιξε το $word")), word)
        }
    }

    @Test
    fun `given a plural that names an Apple word in its one form only, when checked, then it is found`() {
        val entry =
            CatalogEntry(
                StringCatalogId.LOCALIZATION,
                "%lld photos",
                CatalogText.Plural(PluralForms("%lld", "%lld"), PluralForms("%lld photo in iCloud", "%lld photos")),
            )

        assertEquals("iCloud", StringRules.appleWord(entry))
    }

    @Test
    fun `given an Apple word as a plural, an OS or with a non-breaking space, when checked, then it is found`() {
        assertEquals("iPhone", StringRules.appleWord(single("between two iPhones")))
        assertEquals("iPad", StringRules.appleWord(single("on iPadOS")))
        assertEquals("AirDrop", StringRules.appleWord(single("AirDrops")))
        assertEquals("App Store", StringRules.appleWord(single("the App\u00A0Store")))
        assertEquals("Face ID", StringRules.appleWord(single("with Face ID")))
    }

    @Test
    fun `given words that only contain an Apple word, when checked, then nothing is found`() {
        listOf(
            "Filesystem",
            "Mailbox",
            "applesauce",
            "Pineapple",
            "iPhoneography",
            "files",
            "Macro",
            "AppStore",
        ).forEach {
            assertNull(StringRules.appleWord(single(it)), it)
        }
    }

    @Test
    fun `given Android's text with XP, a level or a lock in any case or accent, when checked, then each is reported`() {
        listOf("Earn XP", "ΕΠΙΠΕΔΟ 3", "Επιπέδου", "Next Level", "Unlocks a world", "Locked", "ξεκλειδώνει").forEach {
            assertEquals(1, StringRules.productWordViolations(android(it)).size, it)
        }
        listOf("clock", "block", "Οι δεξιότητές σου", "Open iPhone Settings").forEach {
            assertEquals(emptyList<String>(), StringRules.productWordViolations(android(it)), it)
        }
    }

    @Test
    fun `given values files, when strings written by hand are looked for, then only those are reported`() {
        val violations =
            StringRules.strayViolations(
                mapOf(
                    "app/src/main/res/values/strings.xml" to "<resources><string name=\"a\">A</string></resources>",
                    "widget/src/main/res/values-el/plurals.xml" to "<resources>\n<plurals name=\"b\">",
                    "data/src/main/res/values/ids.xml" to "<resources><item name=\"c\" type=\"string\">C</item>",
                    "data/src/main/res/values/types.xml" to "<resources><item name=\"d\" type=\"id\"/></resources>",
                    "designsystem/src/main/res/values/colors.xml" to
                        "<resources><color name=\"c\">#fff</color></resources>",
                ),
            )

        assertEquals(3, violations.size)
        assertEquals(listOf("app/", "data/", "widget/"), violations.map { it.substringBefore("src") })
    }
}

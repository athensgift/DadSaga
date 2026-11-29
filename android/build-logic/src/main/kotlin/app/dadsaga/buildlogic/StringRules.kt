package app.dadsaga.buildlogic

import java.text.Normalizer
import java.util.Locale

/** The rules on the strings' words (ADR-0085 §4, §6) and on strings written by hand (§2). */
object StringRules {
    /**
     * A shared string that names one of these isn't generated: Android can't say it (ADR-0084 §3, ADR-0085 §4).
     * Matched case-sensitively, with no letter or digit on either side, but a plural `s` or `OS` ("iPhones",
     * "iPadOS"); the space of a two-word name is any space, a non-breaking one included.
     */
    val APPLE_WORDS: List<String> =
        listOf(
            "iPhone",
            "iPad",
            "iOS",
            "Mac",
            "macOS",
            "App Store",
            "AirDrop",
            "Files",
            "iCloud",
            "Mail",
            "Apple",
            "Face ID",
            "Siri",
            "Safari",
            "TestFlight",
        )

    private val appleWordPatterns =
        APPLE_WORDS.associateWith { word ->
            val name = word.split(' ').joinToString("""[\s\p{Zs}]""") { Regex.escape(it) }
            Regex("""(?<![\p{L}\p{N}])$name(?:s|OS)?(?![\p{L}\p{N}])""")
        }

    /**
     * iOS's `CatalogTests` word rules (ADR-0006, ADR-0055, ADR-0059, ADR-0061), for Android's own catalog, which no
     * Swift test reads: no XP, no level, no lock. Shared strings stay `CatalogTests`' to check.
     */
    private val productWords: List<Pair<String, (String) -> Boolean>> =
        listOf(
            "XP" to { text -> "XP" in text },
            "a level" to { text -> folded(text).let { "level" in it || "επιπεδ" in it } },
            "a lock" to
                { text -> folded(text).let { Regex("""(?U)\b(un)?lock""").containsMatchIn(it) || "κλειδ" in it } },
        )

    /** Every module's values files, from the Gradle root, that [strayViolations] reads. */
    const val VALUES_FILES = "*/src/*/res/values*/*.xml"

    private val handWritten =
        Regex("""<(string|plurals|string-array)[\s>]|<item\b[^>]*\btype\s*=\s*["'](string|plurals)["']""")

    /** The first Apple word in [entry]'s key or any of its forms, or null. */
    fun appleWord(entry: CatalogEntry): String? {
        val texts = listOf(entry.key) + entry.text.forms
        return APPLE_WORDS.firstOrNull { word -> texts.any { appleWordPatterns.getValue(word).containsMatchIn(it) } }
    }

    fun productWordViolations(entry: CatalogEntry): List<String> {
        val texts = listOf(entry.key) + entry.text.forms
        return productWords
            .filter { (_, found) -> texts.any(found) }
            .map { (word, _) ->
                "${entry.catalog.path}, \"${entry.key}\": says $word, which the game never does (ADR-0006)."
            }
    }

    /** [files] maps a module's values XML, by its path, to its text: none may hold a string written by hand. */
    fun strayViolations(files: Map<String, String>): List<String> =
        files
            .filterValues { handWritten.containsMatchIn(it) }
            .keys
            .sorted()
            .map {
                "$it: a string written by hand. Every string comes from a catalog and android/strings/names.json " +
                    "(ADR-0085 §2)."
            }

    private fun folded(text: String): String =
        Normalizer
            .normalize(text, Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}"""), "")
            .lowercase(Locale.ROOT)
}

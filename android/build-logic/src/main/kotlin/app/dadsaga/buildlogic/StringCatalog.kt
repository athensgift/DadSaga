package app.dadsaga.buildlogic

import groovy.json.JsonException
import groovy.json.JsonSlurper

/**
 * The string catalogs Android reads (ADR-0085 §1), each with its path from the Gradle root (`android/`). A [shared]
 * catalog is iOS's too, so a string of it that names an Apple product isn't generated (§4).
 * `App/Resources/InfoPlist.xcstrings` holds Info.plist keys that Android has no use for, and isn't read.
 */
enum class StringCatalogId(
    val id: String,
    val path: String,
    val shared: Boolean,
) {
    LOCALIZATION("localization", "../Packages/DadSagaKit/Sources/Localization/Resources/Localizable.xcstrings", true),
    WIDGET("widget", "../Widget/Localizable.xcstrings", true),
    ANDROID("android", "strings/Android.xcstrings", false),
    ;

    companion object {
        fun of(id: String): StringCatalogId? = entries.firstOrNull { it.id == id }
    }
}

data class PluralForms(
    val one: String,
    val other: String,
) {
    val all: List<String> get() = listOf(one, other)
}

sealed interface CatalogText {
    /** Every el and en form, plural forms included. */
    val forms: List<String>

    data class Single(
        val el: String,
        val en: String,
    ) : CatalogText {
        override val forms: List<String> get() = listOf(el, en)
    }

    data class Plural(
        val el: PluralForms,
        val en: PluralForms,
    ) : CatalogText {
        override val forms: List<String> get() = el.all + en.all
    }
}

data class CatalogEntry(
    val catalog: StringCatalogId,
    val key: String,
    val text: CatalogText,
)

/** A catalog as read: its entries, the keys marked not to translate, and what this reader refuses. */
data class CatalogReading(
    val catalog: StringCatalogId,
    val entries: List<CatalogEntry>,
    val skipped: Set<String>,
    val violations: List<String>,
)

/**
 * Reads an Xcode String Catalog (`.xcstrings`). Metadata (`comment`, `extractionState`, `state` and whatever Xcode
 * adds later) is ignored; every shape that carries text must be one this reader understands, so a new one fails
 * rather than being dropped (ADR-0085 §5).
 */
object StringCatalogReader {
    private val languages = listOf("el", "en")
    private val pluralCategories = setOf("one", "other")
    private const val VERSION = "1.0"

    fun read(
        catalog: StringCatalogId,
        json: String,
    ): CatalogReading {
        val root = parsed(json).orEmpty()
        val header =
            listOfNotNull(
                "${catalog.path}: not JSON.".takeIf { root.isEmpty() },
                "${catalog.path}: the source language must be en.".takeIf {
                    root.isNotEmpty() &&
                        root["sourceLanguage"] != "en"
                },
                "${catalog.path}: version ${root["version"]} isn't $VERSION, the one this reader knows."
                    .takeIf { root.isNotEmpty() && root["version"] != VERSION },
            )
        val strings =
            root["strings"] as? Map<*, *>
                ?: return CatalogReading(
                    catalog,
                    emptyList(),
                    emptySet(),
                    header.ifEmpty { listOf("${catalog.path}: no strings.") },
                )
        val skipped = strings.filter { (it.value as? Map<*, *>)?.get("shouldTranslate") == false }.keys
        val results =
            strings
                .filterKeys { it !in skipped }
                .map { (key, value) -> entry(catalog, key as String, value as? Map<*, *>) }
        return CatalogReading(
            catalog = catalog,
            entries = results.mapNotNull { it.first },
            skipped = skipped.map { it as String }.toSet(),
            violations =
                header + results.flatMap { it.second } +
                    stateViolations(
                        catalog,
                        strings.filterKeys { it !in skipped },
                    ),
        )
    }

    private fun parsed(json: String): Map<*, *>? =
        try {
            JsonSlurper().parseText(json) as? Map<*, *>
        } catch (_: JsonException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    /**
     * Android's catalog: every text `translated`, as iOS's `CatalogTests` asks of the shared ones, which it reads and
     * this reader doesn't check again.
     */
    private fun stateViolations(
        catalog: StringCatalogId,
        strings: Map<*, *>,
    ): List<String> =
        if (catalog.shared) {
            emptyList()
        } else {
            strings.flatMap { (key, value) ->
                states(value).filter { it != "translated" }.distinct().map {
                    "${catalog.path}, \"$key\": a text is ${it ?: "without a state"}, not translated."
                }
            }
        }

    private fun states(value: Any?): List<String?> {
        val map = value as? Map<*, *> ?: return emptyList()
        val own = (map["stringUnit"] as? Map<*, *>)?.let { listOf(it["state"] as? String) }.orEmpty()
        return own + map.filterKeys { it != "stringUnit" }.values.flatMap(::states)
    }

    private fun entry(
        catalog: StringCatalogId,
        key: String,
        value: Map<*, *>?,
    ): Pair<CatalogEntry?, List<String>> {
        val where = "${catalog.path}, \"$key\""
        val localizations = value?.get("localizations") as? Map<*, *>
        val perLanguage = languages.associateWith { localization(where, it, localizations?.get(it) as? Map<*, *>) }
        val violations = perLanguage.values.flatMap { it.second }
        if (violations.isNotEmpty()) return null to violations
        val el = perLanguage.getValue("el").first
        val en = perLanguage.getValue("en").first
        return when {
            el is String && en is String -> {
                CatalogEntry(catalog, key, CatalogText.Single(el, en)) to emptyList()
            }

            el is PluralForms && en is PluralForms -> {
                CatalogEntry(catalog, key, CatalogText.Plural(el, en)) to
                    emptyList()
            }

            else -> {
                null to listOf("$where: a plural in one language only.")
            }
        }
    }

    /** A language's text: a `String`, or [PluralForms]. */
    private fun localization(
        where: String,
        language: String,
        localization: Map<*, *>?,
    ): Pair<Any?, List<String>> {
        val at = "$where ($language)"
        val unknown = localization.orEmpty().keys - setOf("stringUnit", "variations")
        return when {
            localization == null -> null to listOf("$at: no text.")
            "substitutions" in localization -> null to listOf("$at: substitutions aren't converted.")
            unknown.isNotEmpty() -> null to listOf("$at: $unknown aren't converted.")
            "variations" in localization -> plural(at, localization["variations"] as? Map<*, *>)
            else -> unit(at, localization["stringUnit"] as? Map<*, *>)
        }
    }

    private fun plural(
        at: String,
        variations: Map<*, *>?,
    ): Pair<Any?, List<String>> {
        val plural = (variations?.get("plural") as? Map<*, *>)?.takeIf { variations.keys == setOf("plural") }
        val forms =
            plural.orEmpty().mapValues { (category, form) ->
                unit("$at, $category", (form as? Map<*, *>)?.get("stringUnit") as? Map<*, *>)
            }
        val violations =
            when {
                plural == null -> {
                    listOf("$at: only plural variations are converted, not ${variations?.keys}.")
                }

                plural.keys != pluralCategories -> {
                    listOf("$at: a plural needs exactly one and other, the el and en categories, not ${plural.keys}.")
                }

                else -> {
                    forms.values.flatMap { it.second }
                }
            }
        return if (violations.isEmpty()) {
            PluralForms(forms.getValue("one").first as String, forms.getValue("other").first as String) to emptyList()
        } else {
            null to violations
        }
    }

    private fun unit(
        at: String,
        stringUnit: Map<*, *>?,
    ): Pair<Any?, List<String>> {
        val value = stringUnit?.get("value") as? String
        return if (value.isNullOrEmpty()) null to listOf("$at: no text.") else value to emptyList()
    }
}

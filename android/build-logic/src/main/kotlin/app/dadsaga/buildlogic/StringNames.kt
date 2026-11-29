package app.dadsaga.buildlogic

import groovy.json.JsonException
import groovy.json.JsonSlurper
import java.text.Normalizer

/** One line of `android/strings/names.json`: the resource name a catalog's key is generated under. */
data class StringName(
    val name: String,
    val catalog: StringCatalogId,
    val key: String,
)

/**
 * `android/strings/names.json` (ADR-0085 §3): the only place names come from. A JSON list, not an object, because a
 * duplicate key in an object is read as the last one, silently. The generator never makes a name up: a key without
 * one fails, with a suggestion. When a key's English changes, its entry's `key` changes and its name stays.
 */
object StringNames {
    const val PATH = "android/strings/names.json"
    private val nameFormat = Regex("[a-z][a-z0-9_]*")
    private const val MAX_LENGTH = 80
    private const val SUGGESTED_WORDS = 5

    /** `R.string.<name>` must compile: no Java or Kotlin keyword or literal. */
    private val reserved =
        listOf(
            "abstract assert boolean break byte case catch char class const continue default do double else enum",
            "extends false final finally float for goto if implements import instanceof int interface long native",
            "new null package private protected public return short static strictfp super switch synchronized this",
            "throw throws transient true try void volatile while as fun in is object typealias typeof val var when",
        ).flatMap { it.split(' ') }.toSet()

    fun read(json: String): Pair<List<StringName>, List<String>> {
        val list =
            try {
                JsonSlurper().parseText(json) as? List<*>
            } catch (_: JsonException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } ?: return emptyList<StringName>() to listOf("$PATH must be a JSON list.")
        val parsed = list.mapIndexed { index, value -> entry(index, value) }
        return parsed.mapNotNull { it.first } to parsed.mapNotNull { it.second }
    }

    private fun entry(
        index: Int,
        value: Any?,
    ): Pair<StringName?, String?> {
        val map = value as? Map<*, *>
        val name = map?.get("name") as? String
        val catalog = (map?.get("catalog") as? String)?.let(StringCatalogId::of)
        val key = map?.get("key") as? String
        val catalogs = StringCatalogId.entries.joinToString { it.id }
        val parsed = if (name != null && catalog != null && key != null) StringName(name, catalog, key) else null
        return if (map?.keys == setOf("name", "catalog", "key") && parsed != null) {
            parsed to null
        } else {
            null to "$PATH, entry $index: must be {\"name\": …, \"catalog\": one of $catalogs, \"key\": …}."
        }
    }

    /** The list's own rules: names well formed, sorted and unique, one per (catalog, key). */
    fun formatViolations(names: List<StringName>): List<String> {
        val malformed =
            names
                .filterNot {
                    nameFormat.matches(
                        it.name,
                    ) && it.name.length <= MAX_LENGTH && it.name !in reserved
                }.map {
                    "$PATH: \"${it.name}\" must be [a-z][a-z0-9_]*, at most $MAX_LENGTH characters, and not a keyword."
                }
        val unsorted =
            listOfNotNull(
                "$PATH must be sorted by name.".takeIf { names.map { it.name } != names.map { it.name }.sorted() },
            )
        val repeatedNames =
            names
                .groupBy { it.name }
                .filterValues { it.size > 1 }
                .keys
                .map { "$PATH: \"$it\" is given twice." }
        val repeatedKeys =
            names.groupBy { it.catalog to it.key }.filterValues { it.size > 1 }.keys.map { (catalog, key) ->
                "$PATH: \"$key\" (${catalog.id}) has more than one name."
            }
        return malformed + unsorted + repeatedNames + repeatedKeys
    }

    /**
     * Every generated entry has a name, and every name points at a generated entry. [denied] maps a shared key to the
     * Apple word it names; [skipped] holds the keys marked not to translate.
     */
    fun coverageViolations(
        names: List<StringName>,
        generated: List<CatalogEntry>,
        denied: Map<Pair<StringCatalogId, String>, String>,
        skipped: Set<Pair<StringCatalogId, String>>,
    ): List<String> {
        val present = generated.map { it.catalog to it.key }.toSet()
        val missing =
            (withSuggestions(names, generated) - names.toSet()).map {
                "no name for \"${it.key}\" in ${it.catalog.path}. Add " +
                    "{\"name\": \"${it.name}\", \"catalog\": \"${it.catalog.id}\", \"key\": \"${it.key}\"} " +
                    "to $PATH; a name never changes once given."
            }
        val stale =
            names.filter { (it.catalog to it.key) !in present }.map {
                val pair = it.catalog to it.key
                val word = denied[pair]
                when {
                    word != null -> {
                        "\"${it.name}\" names a string that says $word: Android can't use it. Delete the entry, and " +
                            "give Android its own sentence in android/strings/Android.xcstrings."
                    }

                    pair in skipped -> {
                        "\"${it.name}\" names \"${it.key}\" (${it.catalog.id}), which is marked not to translate."
                    }

                    else -> {
                        "\"${it.name}\" names \"${it.key}\" (${it.catalog.id}), which the catalog doesn't have. " +
                            "If its English changed, put the new key in this entry and keep the name; " +
                            "if it's gone, delete the entry."
                    }
                }
            }
        return missing + stale
    }

    /** [names] with a suggested name for every entry of [generated] that has none, sorted: `names-suggested.json`. */
    fun withSuggestions(
        names: List<StringName>,
        generated: List<CatalogEntry>,
    ): List<StringName> {
        val named = names.map { it.catalog to it.key }.toSet()
        val taken = names.map { it.name }.toMutableSet()
        val added =
            generated.filter { (it.catalog to it.key) !in named }.map { entry ->
                StringName(suggested(entry, taken).also { taken += it }, entry.catalog, entry.key)
            }
        return (names + added).sortedBy { it.name }
    }

    /** Only ever printed: the English key folded to ASCII, its first words, `widget_` before a widget key. */
    fun suggested(
        entry: CatalogEntry,
        taken: Set<String>,
    ): String {
        val words =
            Normalizer
                .normalize(entry.key, Normalizer.Form.NFD)
                .replace(Regex("""\p{Mn}"""), "")
                .lowercase()
                .replace(Regex("""%(\d+\$)?(@|lld)|%%"""), " ")
                .replace(Regex("['’]"), "")
                .split(Regex("[^a-z0-9]+"))
                .filter { it.isNotEmpty() }
                .take(SUGGESTED_WORDS)
        val base =
            (if (entry.catalog == StringCatalogId.WIDGET) listOf("widget") + words else words)
                .joinToString("_")
                .ifEmpty { "text" }
                .let { if (it.first().isDigit() || it in reserved) "text_$it" else it }
        if (base !in taken) return base
        return generateSequence(2) { it + 1 }.map { "${base}_$it" }.first { it !in taken }
    }

    fun json(names: List<StringName>): String =
        names.joinToString(",\n", "[\n", "\n]\n") {
            "  {\"name\": ${quoted(it.name)}, \"catalog\": ${quoted(it.catalog.id)}, \"key\": ${quoted(it.key)}}"
        }

    private fun quoted(text: String): String =
        buildString {
            append('"')
            text.forEach { character ->
                when {
                    character == '"' -> append("\\\"")
                    character == '\\' -> append("\\\\")
                    character < ' ' -> append("\\u%04x".format(character.code))
                    else -> append(character)
                }
            }
            append('"')
        }
}

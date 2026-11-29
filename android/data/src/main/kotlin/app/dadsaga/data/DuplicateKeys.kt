package app.dadsaga.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive

/**
 * Refuses an object that has the same key twice. Swift's `JSONDecoder` keeps the first value and kotlinx.serialization
 * the last, so both apps would load such a file and read different cards, with no test to tell. Refusing it here
 * makes the difference loud: Android's tests fail on the file (`contract/README.md`, `undecodable`).
 *
 * [text] must be JSON that has already been parsed: the scan only tracks strings and nesting. Keys are compared
 * decoded, as both parsers compare them, so `"a"` and `"\u0061"` are the same key.
 */
internal fun rejectDuplicateKeys(text: String) {
    DuplicateKeyScan(text).run()
}

private class DuplicateKeyScan(
    private val text: String,
) {
    /** One entry per open object or array: the keys seen so far, or `null` for an array. */
    private val open = ArrayDeque<MutableSet<String>?>()
    private var index = 0

    fun run() {
        while (index < text.length) {
            when (text[index]) {
                '{' -> open.addLast(mutableSetOf())
                '[' -> open.addLast(null)
                '}', ']' -> open.removeLast()
                '"' -> string()
            }
            index++
        }
    }

    /** Reads the string that starts at [index], leaves [index] on its closing quote, and records it if it is a key. */
    private fun string() {
        val start = index + 1
        index = start
        while (text[index] != '"') {
            index += if (text[index] == '\\') 2 else 1
        }
        val keys = open.lastOrNull() ?: return
        if (!isKey()) return
        val key = Json.parseToJsonElement(text.substring(start - 1, index + 1)).jsonPrimitive.content
        if (!keys.add(key)) throw JsonReadException("$key appears twice in one object")
    }

    private fun isKey(): Boolean {
        var next = index + 1
        while (text[next].isWhitespace()) next++
        return text[next] == ':'
    }
}

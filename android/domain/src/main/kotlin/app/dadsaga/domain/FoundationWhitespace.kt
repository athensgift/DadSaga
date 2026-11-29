package app.dadsaga.domain

/**
 * The string trimmed as Foundation's `trimmingCharacters(in: .whitespacesAndNewlines)` trims it (contract/README.md,
 * "Names"), for every rule that checks a name: [ProfileRules] and [SagaCopyRules]. Never Kotlin's `trim()` or
 * `isBlank()`, Java's `strip()` or Java's `String.trim()`: each drops or keeps other characters. Every character
 * Foundation trims is in the BMP, so a `Char` is enough.
 */
internal fun String.trimmingWhitespacesAndNewlines(): String = trim(::isFoundationWhitespace)

/**
 * CoreFoundation's own list, not a Unicode category: tab to carriage return, U+0085, U+2028 and U+2029, and the
 * spaces U+0020, U+00A0, U+1680, U+2000 to U+200B (the zero width space included), U+202F, U+205F and U+3000.
 */
private fun isFoundationWhitespace(char: Char): Boolean =
    when (char) {
        in '\u0009'..'\u000D', ' ', '\u0085', ' ', ' ', in ' '..'​', ' ', ' ',
        ' ', ' ', '　',
        -> true

        else -> false
    }

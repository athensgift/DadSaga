package app.dadsaga.domain

/**
 * The string trimmed as Foundation's `trimmingCharacters(in: .whitespacesAndNewlines)` trims it (contract/README.md,
 * "Names"), for every rule that checks a name ([ProfileRules], [SagaCopyRules]) and for the note of an entry
 * (`:application`); `:data` and `:presentation` use the same one when they trim. Never Kotlin's `trim()` or
 * `isBlank()`, Java's `strip()` or Java's `String.trim()`: each drops or keeps other characters. Every character
 * Foundation trims is in the BMP, so a `Char` is enough.
 */
fun String.trimmingWhitespacesAndNewlines(): String = trim(::isFoundationWhitespace)

/**
 * CoreFoundation's own list, not a Unicode category: tab to carriage return, U+0085, U+2028 and U+2029, and the
 * spaces U+0020, U+00A0, U+1680, U+2000 to U+200B (the zero width space included), U+202F, U+205F and U+3000.
 */
private fun isFoundationWhitespace(char: Char): Boolean =
    when (char) {
        in '\u0009'..'\u000D', '\u0020', '\u0085', '\u00A0', '\u1680', in '\u2000'..'\u200B', '\u2028', '\u2029',
        '\u202F', '\u205F', '\u3000',
        -> true

        else -> false
    }

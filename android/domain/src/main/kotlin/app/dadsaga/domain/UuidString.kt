package app.dadsaga.domain

import java.util.UUID

/**
 * The id as Swift's `UUID.uuidString` writes it: uppercase. Java's `toString()` is lowercase, and every rule that
 * hashes an id or orders by one reads this string (contract/README.md, "Ids, hashes and ties"). The one place the case
 * is made. Kotlin's `uppercase()` doesn't depend on the locale.
 */
val UUID.uuidString: String get() = toString().uppercase()

private const val UUID_LENGTH = 36
private val HYPHENS = setOf(8, 13, 18, 23)

/**
 * The id [uuidString] names, as Swift's `UUID(uuidString:)` reads one: exactly 36 characters, hyphens at 8, 13, 18 and
 * 23, ASCII hex digits of either case elsewhere; otherwise none. Never `UUID.fromString` alone, which takes
 * `1-1-1-1-1` (JDK-8216407), nor `kotlin.uuid.Uuid.parse`, which takes 32 digits with no hyphens.
 */
fun uuidOrNull(uuidString: String): UUID? {
    if (uuidString.length != UUID_LENGTH) return null
    val wellFormed =
        uuidString.withIndex().all { (index, char) ->
            if (index in HYPHENS) char == '-' else char in '0'..'9' || char in 'a'..'f' || char in 'A'..'F'
        }
    return if (wellFormed) UUID.fromString(uuidString) else null
}

package app.dadsaga.domain

import java.util.UUID

/**
 * The id as Swift's `UUID.uuidString` writes it: uppercase. Java's `toString()` is lowercase, and every rule that
 * hashes an id or orders by one reads this string (contract/README.md, "Ids, hashes and ties"). The one place the case
 * is made. Kotlin's `uppercase()` doesn't depend on the locale.
 */
val UUID.uuidString: String get() = toString().uppercase()

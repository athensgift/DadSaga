package app.dadsaga.data.persistence

import app.dadsaga.domain.uuidOrNull
import java.util.UUID

/** What was read from the store doesn't make sense: shown as a failure, never guessed at (ADR-0088 §5). */
internal sealed interface StoredDataError {
    /** A child's birth day names no day the Gregorian calendar has. */
    data class UnreadableBirthDay(
        val childID: String,
    ) : StoredDataError

    /** Kotlin only: an id stored as text that isn't a UUID as Swift writes one. */
    data class UnreadableID(
        val value: String,
    ) : StoredDataError
}

/** What a read of a damaged row throws: the first problem found, as a value that compares (ADR-0087 §3). */
internal class StoredDataException(
    val error: StoredDataError,
) : Exception(error.toString())

/** The id [raw] names, or a throw: a damaged row is never read as another id, nor skipped. */
internal fun storedID(raw: String): UUID =
    uuidOrNull(raw) ?: throw StoredDataException(StoredDataError.UnreadableID(raw))

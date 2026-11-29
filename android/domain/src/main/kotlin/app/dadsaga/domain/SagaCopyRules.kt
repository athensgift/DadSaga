package app.dadsaga.domain

/** Why a saga read from a copy can't be stored as it is. */
enum class SagaCopyRuleError {
    /** No child in the family: none at all, or every one removed. */
    NO_CHILD,
    DUPLICATE_CHILD,
    EMPTY_CHILD_NAME,
    DUPLICATE_ENTRY,

    /** An entry with more than [ProgressEvent.PHOTO_LIMIT] photos. */
    TOO_MANY_PHOTOS,

    /** One photo on two entries, or twice on one: deleting one entry would take it from the other. */
    SHARED_PHOTO,
}

/** Thrown by [SagaCopyRules.checked]. */
class SagaCopyRuleException(
    val error: SagaCopyRuleError,
) : Exception(error.name)

/**
 * What a saga from a copy must be before it replaces the one on the phone (ADR-0057 §7): what the store itself can't
 * hold or the app could never have written, whatever the copy's file is. The checks run in this order, and the first
 * that fails is the error.
 *
 * The family may hold any number of children from one (ADR-0065 §5): a version where two parents add children writes
 * copies with more than [PlayerProfile.MAX_CHILDREN], the limit on adding. Ids are unique, and names non-empty, across
 * every child, removed ones included.
 *
 * Deliberately not checked: content ids and the hero (unknown ones are handled as everywhere, ADR-0048 §5), a birth
 * day after today (a copy made in another time zone), an entry whose child has left the family (the app keeps those
 * too), and an entry's author (a partner's entries carry theirs).
 *
 * The file's own limits (entry sizes, a photo's pixels, photo ids as UUIDs, checksums, the format's kind and version)
 * are each format's, not these rules': Android's copy is a format of its own (ADR-0084 §4).
 */
object SagaCopyRules {
    fun checked(saga: StoredSaga) {
        if (saga.profile.children.isEmpty()) refuse(SagaCopyRuleError.NO_CHILD)
        val children = saga.profile.children + saga.profile.removedChildren
        if (!children.map { it.id }.allUnique()) refuse(SagaCopyRuleError.DUPLICATE_CHILD)
        if (children.any { it.name.trimmingWhitespacesAndNewlines().isEmpty() }) {
            refuse(SagaCopyRuleError.EMPTY_CHILD_NAME)
        }
        if (!saga.events.map { it.id }.allUnique()) refuse(SagaCopyRuleError.DUPLICATE_ENTRY)
        if (saga.events.any { it.photoIDs.size > ProgressEvent.PHOTO_LIMIT }) refuse(SagaCopyRuleError.TOO_MANY_PHOTOS)
        if (!saga.photoIDs.allUnique()) refuse(SagaCopyRuleError.SHARED_PHOTO)
    }

    private fun <T> List<T>.allUnique(): Boolean = toSet().size == size

    private fun refuse(error: SagaCopyRuleError): Nothing = throw SagaCopyRuleException(error)
}

package app.dadsaga.domain

/**
 * Content stored events and choices point to by id (ADR-0048 §5). An id never goes away once shipped: a rename keeps
 * the old one in [formerIDs], so what the dad recorded under it still counts.
 */
interface ContentItem {
    val id: String

    /** Ids this item had before a rename, oldest first. */
    val formerIDs: List<String>

    /** Whether [id] is this item's id now or was before a rename. */
    fun has(id: String): Boolean = this.id == id || id in formerIDs
}

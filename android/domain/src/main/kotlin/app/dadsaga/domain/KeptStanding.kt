package app.dadsaga.domain

/**
 * What the store keeps so a deletion never lowers the title (ADR-0055 §3). The title only grows. The closed card goes
 * back only when an Undo takes back the title it was for. A new saga keeps nothing: `KeptStanding()`.
 */
data class KeptStanding(
    /** The highest title the dad held when he last deleted an entry. `null` before any deletion. */
    val titleID: String? = null,
    /**
     * The title whose card he closed last, or the one he still held after an Undo took that title back
     * ([DadStanding.seenAfterUndo]).
     */
    val seenTitleID: String? = null,
) {
    /**
     * What is kept once [other] is kept too: the higher of the two titles, whatever the order they come in, since a
     * kept title never goes down (ADR-0055 §3, ADR-0065 §4). A kept title the content doesn't know is never replaced:
     * a newer version kept it, and only ever keeps a higher one; for the same reason one arriving is taken over a
     * known one. Of two titles of the same rank, the kept one stays. [seenTitleID] is untouched.
     */
    fun keeping(
        other: String?,
        catalog: ContentCatalog,
    ): KeptStanding {
        // Swift's three guards, in their order: either none, the kept one unknown, the arriving one unknown.
        val current = titleID
        val kept = current?.let(catalog::title)
        val arriving = other?.let(catalog::title)
        return when {
            other == null || current == null -> copy(titleID = current ?: other)
            kept == null -> this
            arriving == null || arriving.order > kept.order -> copy(titleID = other)
            else -> this
        }
    }
}

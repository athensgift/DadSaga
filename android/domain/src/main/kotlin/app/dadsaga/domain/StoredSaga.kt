package app.dadsaga.domain

/**
 * Everything the store keeps of one saga, read or written as a whole: what a copy of the saga carries (ADR-0057 §2),
 * and what a restore replaces. Content ids are kept exactly as stored, known or not (ADR-0057 §5).
 */
data class StoredSaga(
    /** The player, with the family and the children removed from it ([PlayerProfile.removedChildren]). */
    val profile: PlayerProfile,
    /** Every entry, oldest first. No rule checks the order: the store keeps its own. */
    val events: List<ProgressEvent>,
    val outfit: Outfit,
    val kept: KeptStanding,
) {
    /** Every entry's photos, entry by entry, in the dad's order. */
    val photoIDs: List<String> get() = events.flatMap { it.photoIDs }

    /**
     * The same saga with each photo id replaced by `newIDs[id]`. An id with no replacement leaves its entry, never
     * kept under its old id; the others keep their order, so the cover stays the cover when it has one.
     */
    fun replacingPhotoIDs(newIDs: Map<String, String>): StoredSaga =
        copy(events = events.map { event -> event.copy(photoIDs = event.photoIDs.mapNotNull { newIDs[it] }) })
}

package app.dadsaga.application

/**
 * One photo of an entry as it should be once an edit is saved (ADR-0042): one already kept, by its id, or a new one.
 * An edit gives the whole list in the dad's order, so one shape covers adding several, removing one and choosing the
 * cover (the first).
 */
sealed interface EntryPhoto {
    data class Kept(
        val id: String,
    ) : EntryPhoto

    /**
     * Not a data class: a generated `equals` would compare the array by identity, and nothing compares added photos.
     */
    class Added(
        val data: ByteArray,
    ) : EntryPhoto
}

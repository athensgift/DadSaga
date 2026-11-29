package app.dadsaga.application

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent

// The ports the use cases depend on, implemented in the Data layer (ADR-0007). Each has only the members its callers
// use so far, with the Swift core's signatures: a later use case adds members and never changes one (ADR-0087 §1).

/** Port for reading game content. Implemented in the Data layer; use cases depend only on this interface. */
interface ContentRepository {
    suspend fun fetchCatalog(): ContentCatalog
}

/** Port for the log of things the dad has done. The game itself only ever adds events (ADR-0006). */
interface ProgressRepository {
    suspend fun fetchEvents(): List<ProgressEvent>

    suspend fun add(event: ProgressEvent)

    /**
     * Adds a boss or a first unless it is already recorded with the child: a boss by the same author, a first by
     * anyone (ADR-0065 §3.3). Checked and stored in one step, so two saves at the same moment can never both land.
     * Returns whether it was added.
     */
    suspend fun addUnlessRecorded(event: ProgressEvent): Boolean
}

/** Port for the player profile (the dad and his children) stored on the device. Implemented in the Data layer. */
interface ProfileRepository {
    /** `null` until onboarding has been completed. The family in order, and the children removed from it. */
    suspend fun fetchProfile(): PlayerProfile?
}

/** Port for the photos of entries. They stay on the device (ADR-0004); only their id is stored with the entry. */
interface PhotoStore {
    /** Stores image data (any common format) and returns its id. */
    suspend fun save(imageData: ByteArray): String

    /** Never throws, as the Swift port's `delete` can't: a file it can't delete stays for the orphan sweep. */
    suspend fun delete(id: String)
}

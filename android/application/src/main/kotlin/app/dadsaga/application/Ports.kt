package app.dadsaga.application

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.StoredSaga
import java.util.UUID

// The ports the use cases depend on, implemented in the Data layer (ADR-0007). Each has only the members its callers
// use so far, with the Swift core's signatures: a later use case adds members and never changes one (ADR-0087 §1).

/** Port for reading game content. Implemented in the Data layer; use cases depend only on this interface. */
interface ContentRepository {
    suspend fun fetchCatalog(): ContentCatalog
}

/**
 * Port for the log of things the dad has done. The game itself only ever adds events (ADR-0006); `delete` exists for
 * the dad correcting his own entries (ADR-0021).
 */
interface ProgressRepository {
    suspend fun fetchEvents(): List<ProgressEvent>

    suspend fun add(event: ProgressEvent)

    /**
     * Adds a boss or a first unless it is already recorded with the child: a boss by the same author, a first by
     * anyone (ADR-0065 §3.3). Checked and stored in one step, so two saves at the same moment can never both land.
     * Returns whether it was added.
     */
    suspend fun addUnlessRecorded(event: ProgressEvent): Boolean

    /** Removes the stored entry; its photo files are the caller's. An id that isn't stored deletes nothing. */
    suspend fun delete(id: UUID)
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

/**
 * What the store keeps so a deletion never lowers the dad's title (ADR-0055 §3). The title only grows. The closed card
 * goes back only when an Undo takes back the title it was for.
 */
interface StandingRepository {
    /** `KeptStanding()` while there is no family: nothing kept. */
    suspend fun fetchKept(): KeptStanding

    /**
     * Keeps the title held, before a deletion: only when it is higher than the one kept, by `KeptStanding.keeping`
     * against what is stored when this is written, so a title kept meanwhile is never lowered (ADR-0068 §3). Writes
     * nothing while there is no family.
     */
    suspend fun keep(
        titleID: String,
        catalog: ContentCatalog,
    )

    /**
     * The title whose card counts as closed: the one the dad closed, or, after an Undo took that title back, the one
     * he still holds. Writes nothing while there is no family.
     */
    suspend fun markSeen(titleID: String)
}

/** Port for the dad's wardrobe choices. */
interface OutfitRepository {
    suspend fun fetchOutfit(): Outfit
}

/**
 * Port for the saga as a whole: read it all, replace it all, or erase it all, each in one write, so either all of it
 * happens or none of it does (ADR-0030 §8, ADR-0057 §7).
 */
interface WholeSagaRepository {
    /**
     * The profile, the children (those removed from the family apart), every entry the store maps, the wardrobe and
     * the kept standing, read together. `null` when there is no profile.
     */
    suspend fun readAll(): StoredSaga?
}

package app.dadsaga.application

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.Preferences
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.Skill
import app.dadsaga.domain.StoredSaga
import java.io.File
import java.time.Instant
import java.util.UUID

// The ports the use cases depend on, implemented in the Data layer (ADR-0007). Each has only the members its callers
// use so far, with the Swift core's signatures: a later use case adds members and never changes one (ADR-0087 §1).

/** Port for reading game content. Implemented in the Data layer; use cases depend only on this interface. */
interface ContentRepository {
    suspend fun fetchCatalog(): ContentCatalog
}

/**
 * Port for the log of things the dad has done. The game itself only ever adds events (ADR-0006); `update` and
 * `delete` exist for the dad correcting his own entries (ADR-0021).
 */
interface ProgressRepository {
    suspend fun fetchEvents(): List<ProgressEvent>

    /**
     * The photo ids of every stored entry, those [fetchEvents] leaves out included (content the app no longer knows),
     * whatever the child: a removed child's, and a child with no row. Read from the photo rows themselves, never
     * through [fetchEvents]'s mapping. A photo not in it belongs to no entry (ADR-0048 §6). Throws when the store
     * can't be read, never an empty set in its place.
     */
    suspend fun referencedPhotoIDs(): Set<String>

    suspend fun add(event: ProgressEvent)

    /**
     * Adds a boss or a first unless it is already recorded with the child: a boss by the same author, a first by
     * anyone (ADR-0065 §3.3). Checked and stored in one step, so two saves at the same moment can never both land.
     * Returns whether it was added.
     */
    suspend fun addUnlessRecorded(event: ProgressEvent): Boolean

    /**
     * Sets the stored entry's date, note and photos to [event]'s where they differ; never its author, kind, content
     * or child, and an equal value is never written (ADR-0065 §1). Throws `ProgressException(UnknownEvent)` if there
     * is none (deleted meanwhile), so a caller that wrote photos for it can remove them again.
     */
    suspend fun update(event: ProgressEvent)

    /** Removes the stored entry; its photo files are the caller's. An id that isn't stored deletes nothing. */
    suspend fun delete(id: UUID)
}

/**
 * Port for the player profile (the dad and his children) stored on the device. Implemented in the Data layer. An edit
 * says what changed, never the whole profile, so a field it doesn't name keeps what is stored (ADR-0065 §1, §4).
 */
interface ProfileRepository {
    /** `null` until onboarding has been completed. The family in order, and the children removed from it. */
    suspend fun fetchProfile(): PlayerProfile?

    /**
     * Onboarding: the one player and their children, in order, in one write. Throws
     * `ProfileEditException(ProfileExists)` when a player is stored: one per phone (ADR-0065 §5); a restore goes
     * through [WholeSagaRepository].
     */
    suspend fun create(profile: PlayerProfile)

    /**
     * What "My family" changed (ADR-0065 §4): a child or field the edit doesn't name stays as stored; a removed id
     * marks that child removed, their row and entries kept; a removed child is never changed or added again, and an
     * id the edit both adds and removes is not added; an added child goes after every stored one. Throws
     * `ProfileEditException(NoProfile)` before onboarding, and, writing nothing, `ProfileValidationException` with
     * `NoChildren` when the edit would leave no child and `TooManyChildren` when it adds a child past
     * `PlayerProfile.MAX_CHILDREN`: both checked against the family as stored when the edit is written (ADR-0068 §3).
     */
    suspend fun save(edit: FamilyEdit)

    /** Sets only the hero fields [edit] names. Throws `ProfileEditException(NoProfile)` before onboarding. */
    suspend fun save(edit: HeroEdit)

    /**
     * Brings a removed child back into the family, in their place, with every entry (ADR-0065 §4). Throws, writing
     * nothing, `ProfileEditException(NotRemoved)` when no removed child has this id, and
     * `ProfileValidationException(TooManyChildren)` while the family holds `PlayerProfile.MAX_CHILDREN` or more:
     * bringing back is adding, checked against the family as stored (ADR-0068 §3).
     */
    suspend fun bringBack(childID: UUID)

    /**
     * Deletes a removed child for good, with every entry with them, whoever recorded it, in one write (ADR-0065 §4).
     * Returns those entries' photo ids, unknown kinds included, for the caller to delete the files. Throws
     * `ProfileEditException(NotRemoved)`, writing nothing, when no removed child has this id: a child in the family is
     * never deleted this way.
     */
    suspend fun deleteForGood(childID: UUID): List<String>
}

/**
 * Port for the photos of entries. They stay on the device (ADR-0004); only their id is stored with the entry. The
 * photo folder is the store's alone (ADR-0087 §8).
 */
interface PhotoStore {
    /** Stores image data (any common format) and returns its id. */
    suspend fun save(imageData: ByteArray): String

    /**
     * A JPEG copy whose longest side is at most [maxPixelSize], decoded straight from the file so the full photo never
     * sits in memory: the stored file itself when it is no larger (ADR-0042 §1). `null` if there is no photo with that
     * id, it can't be read, or [maxPixelSize] is below 1. Never throws (ADR-0087 §1).
     */
    suspend fun thumbnail(
        id: String,
        maxPixelSize: Int,
    ): ByteArray?

    /** Never throws, as the Swift port's `delete` can't: a file it can't delete stays for the orphan sweep. */
    suspend fun delete(id: String)

    /**
     * Wipes every photo: the folder goes, whole. Only starting over uses this. Never throws (ADR-0087 §1): a file it
     * leaves is named by nothing, and the next start over removes the folder (ADR-0030 §8).
     */
    suspend fun deleteAll()

    /**
     * Every photo file this store wrote, with when it was written: regular files straight in its folder, named
     * `<UUID>.jpg`, the id being the name [save] gave. No folder yet is no photos; a folder that can't be listed
     * throws, so a sweep that can't see the files deletes none (ADR-0048 §6).
     */
    suspend fun storedPhotos(): List<StoredPhoto>

    /**
     * The stored file's bytes, as they are: what a copy carries (ADR-0057 §6). Throws when there is no photo with that
     * id or it can't be read.
     */
    suspend fun storedData(id: String): ByteArray

    /**
     * Stores a photo read from a copy as it is, never decoded or encoded again, and returns its new id (ADR-0057 §7).
     * Only a JPEG of at most [StoredPhoto.ADOPTED_LONGEST_SIDE] px a side is taken: anything else throws, storing
     * nothing.
     */
    suspend fun adopt(jpeg: ByteArray): String

    /**
     * Those of [among] whose file is there and is a photo [adopt] would take: what a copy can carry, so one damaged
     * photo never makes a copy that can't be opened (ADR-0075). Throws when the folder can't be listed, and
     * `CancellationException` when cancelled, never a partial answer.
     */
    suspend fun readablePhotos(among: Set<String>): Set<String>
}

/** A photo file and when it was written; [savedAt] is `null` when the date can't be read. */
data class StoredPhoto(
    val id: String,
    val savedAt: Instant?,
) {
    companion object {
        /** The longest side of a stored photo, in pixels (ADR-0016). Asking for this size gives the file as it is. */
        const val LONGEST_SIDE = 2048

        /** The longest side of a photo a copy may bring, in pixels, as on iOS (ADR-0091 §5). */
        const val ADOPTED_LONGEST_SIDE = 8192
    }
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

    /**
     * Changes one slot and returns the whole outfit, in one step, so changes to two slots at once never undo each
     * other. [OutfitChoice.Automatic] clears the slot.
     */
    suspend fun setChoice(
        choice: OutfitChoice,
        skill: Skill,
    ): Outfit
}

/**
 * Port for the dad's preferences. They belong to the phone, not to the saga, so starting over keeps them
 * (ADR-0030 §3).
 */
interface PreferencesRepository {
    /** [Preferences.DEFAULT]'s value for anything never saved, or that can't be read. Never throws (ADR-0087 §1). */
    suspend fun fetch(): Preferences

    /** Never throws: a save that fails is dropped, and the screen keeps the value it shows. */
    suspend fun save(preferences: Preferences)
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

    /**
     * Starting over: every row deleted in one write (ADR-0030 §8): the profile, every child (the removed ones too),
     * every entry with its photo rows, the outfit and the kept standing. Throws, having deleted nothing, when the
     * write fails.
     */
    suspend fun eraseAll()

    /**
     * A restore (ADR-0057 §7): every row deleted and [saga]'s inserted in one write, the profile's id and kept standing
     * being the saga's. Throws, having changed nothing, when the write fails.
     */
    suspend fun replaceAll(saga: StoredSaga)
}

/** Port for the file a copy of the saga lives in (ADR-0057 §3, ADR-0090): writing it and reading it back. */
interface SagaCopyFiles {
    /**
     * Writes [copy] to a new file in the app's cache, in place of any copy made before. [photo] gives each photo's
     * stored bytes as the file needs them, so only one photo is in memory at a time. Leaves no file when it throws,
     * cancelled included.
     */
    suspend fun write(
        copy: SagaCopy,
        photo: suspend (id: String) -> ByteArray,
        progress: (Double) -> Unit,
    ): MadeSagaCopy

    /**
     * Reads [file], which the dad picked. Each photo goes to [adopt] as it is read, which stores it and returns its new
     * id; the copy comes back pointing at those ids. A file that isn't a copy, is a newer format or holds a saga the
     * rules refuse throws before any photo is adopted. Throws `SagaCopyException`, or `CancellationException`.
     */
    suspend fun read(
        file: PickedFile,
        adopt: suspend (photo: ByteArray) -> String,
        progress: (Double) -> Unit,
    ): SagaCopy

    /**
     * Copies [made] into [to], a new document the dad chose in the system's file picker (ADR-0109 §8). [progress] goes
     * from 0 to 1. A failure or a cancel deletes the document again, best effort; a full disk is `NotEnoughSpace`.
     * Throws `SagaCopyException`, or `CancellationException`. The copy in the cache stays, to be saved again.
     */
    suspend fun save(
        made: MadeSagaCopy,
        to: PickedFile,
        progress: (Double) -> Unit,
    )

    /** Deletes every file [write] left in the cache. Never throws. */
    suspend fun discardTemporaryFiles()
}

/** A file the dad picked, by the text of its Uri, so this layer stays plain Kotlin; only Data opens it. */
@JvmInline
value class PickedFile(
    val uri: String,
)

/** A copy written and ready to be saved or sent. */
data class MadeSagaCopy(
    val file: File,
    val byteCount: Long,
) {
    companion object {
        /**
         * The copy's own media type (ADR-0090 §2), its `mimetype` entry and the type the file picker saves it as
         * (ADR-0109 §8).
         */
        const val MEDIA_TYPE = "application/vnd.dadsaga.android-copy+zip"
    }
}

/** One photo the phone's camera app writes: [uri] is the app's own provider's Uri as text, parsed only where the
 *  camera opens (ADR-0103 §3). */
data class CameraShot(
    val id: UUID,
    val uri: String,
)

/** When a photo was taken, as written in it: a wall clock with no zone, not yet checked (ADR-0101 §4). */
data class PhotoTakenTime(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val second: Int,
)

/** A photo brought into an entry as its draft copy (ADR-0103 §4), with its taken time when one was asked for. */
class IncomingPhoto(
    val data: ByteArray,
    val takenTime: PhotoTakenTime?,
)

/**
 * Port for the photos the dad picks or takes, each made a draft copy as it arrives: upright, at most the store's size,
 * a JPEG with none of the original's metadata (ADR-0103 §2–§4). Nothing it reads stays on the phone.
 */
interface IncomingPhotoFiles {
    /**
     * [photo] as a draft copy, with its taken time when [readsTakenTime]. `null` when it can't be opened, is too large
     * or isn't an image the phone decodes. Its cached copy is deleted however it ends, cancelled included.
     */
    suspend fun picked(
        photo: PickedFile,
        readsTakenTime: Boolean,
    ): IncomingPhoto?

    /** A new place for the camera app to write one photo; `null` when the cache can't hold one (full, unwritable). */
    suspend fun newCameraShot(): CameraShot?

    /** The photo the camera app wrote for [shot], as a draft copy; `null` when it wrote nothing usable. Its file is
     *  deleted either way, cancelled included. A shot never carries a time: it says when the photo was taken, not the
     *  moment. */
    suspend fun cameraShot(shot: CameraShot): ByteArray?

    /** Deletes [shot]'s file, when the camera app came back with nothing, even when cancelled. Never throws. */
    suspend fun discard(shot: CameraShot)

    /** Deletes every pick and shot an earlier run left, at start. Never throws. */
    suspend fun discardLeftovers()
}

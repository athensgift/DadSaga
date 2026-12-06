package app.dadsaga.presentation.shared

import app.dadsaga.application.EntryPhoto
import app.dadsaga.domain.ProgressEvent
import java.time.Instant
import java.util.UUID

/** Where a photo on screen comes from, iOS's `PhotoSource`. */
sealed interface PhotoSource {
    /** A photo stored on the device, by id. */
    data class Stored(
        val id: String,
    ) : PhotoSource

    /**
     * A photo just picked or taken, its draft copy not stored yet. A plain class, not a data class: a generated
     * `equals` would compare the array by identity (detekt's ArrayInDataClass); it is equal by content, so the state
     * and the tests compare.
     */
    class Picked(
        val data: ByteArray,
    ) : PhotoSource {
        override fun equals(other: Any?): Boolean = other is Picked && data.contentEquals(other.data)

        override fun hashCode(): Int = data.contentHashCode()
    }
}

/**
 * One photo in a sheet's photo field: stored with the entry, or picked and waiting for the save, iOS's `PhotoDraft`.
 *
 * @property key the stored id, or "picked-<uuid>" for a new one: what the actions and the viewer name the photo by.
 * @property takenAt when a photo picked from the gallery says it was taken (ADR-0101); `null` for a stored photo, a
 *   camera shot or a photo that says no time. Nothing sets it on a quest or boss (2.6d-iii's firsts read it).
 */
data class PhotoDraft(
    val key: String,
    val source: PhotoSource,
    val takenAt: Instant? = null,
) {
    companion object {
        fun stored(id: String) = PhotoDraft(id, PhotoSource.Stored(id))

        fun picked(
            photo: PickedPhoto,
            key: String = "picked-${UUID.randomUUID()}",
        ) = PhotoDraft(key, PhotoSource.Picked(photo.data), photo.takenAt)
    }
}

/** A photo just picked or taken, with when it says it was taken, if it says so. Not a data class: it holds an array. */
class PickedPhoto(
    val data: ByteArray,
    val takenAt: Instant? = null,
)

/** What a batch of photos brought: the photos as they now are, and how many of the batch were left out. */
data class PhotosArrived(
    val drafts: PhotoDrafts,
    val unread: Int,
)

/**
 * The photos an entry will have once saved, as the dad arranges them: in his order, the first the cover, at most
 * [LIMIT] (ADR-0042 §3), iOS's `PhotoDrafts`. Immutable: each change returns the new value.
 *
 * @property loadingCount photos being read: they hold their room, keep the save waiting and count as unsaved, so a
 *   save or a close in the meantime never drops them.
 */
data class PhotoDrafts(
    val items: List<PhotoDraft> = emptyList(),
    val loadingCount: Int = 0,
) {
    /** How many more fit. */
    val remaining: Int get() = maxOf(LIMIT - items.size - loadingCount, 0)

    val isLoading: Boolean get() = loadingCount > 0

    val isFull: Boolean get() = remaining == 0

    val isEmpty: Boolean get() = items.isEmpty()

    /** Adds picked photos after the others, as many as fit; the rest are left out. */
    fun append(photos: List<PickedPhoto>): PhotoDrafts =
        copy(
            items =
                items + photos.take(remaining).map { PhotoDraft.picked(it) },
        )

    /** [count] photos are being read: room is kept for as many as fit. */
    fun startLoading(count: Int): PhotoDrafts = copy(loadingCount = loadingCount + count.coerceIn(0, remaining))

    /**
     * A batch that kept [reserved] places has been read: its places are given back, then [readable] are added as far
     * as they fit. Unlike iOS's, only this batch's places go, so two batches in flight account separately (ADR-0103,
     * "2.6d-ii, as built" D4). [picked] is how many the batch asked for; the result says how many were left out
     * (unreadable or not fitting). Given up (nothing readable, nothing picked), it reports none.
     */
    fun finishLoading(
        reserved: Int,
        readable: List<PickedPhoto> = emptyList(),
        picked: Int = 0,
    ): PhotosArrived {
        val released = copy(loadingCount = maxOf(loadingCount - reserved, 0))
        val added = minOf(readable.size, released.remaining)
        return PhotosArrived(released.append(readable), maxOf(picked - added, 0))
    }

    fun remove(key: String): PhotoDrafts = copy(items = items.filterNot { it.key == key })

    /** Moves the photo first; the others keep their order. An unknown key or the cover already: the same value. */
    fun makeCover(key: String): PhotoDrafts {
        val index = items.indexOfFirst { it.key == key }
        if (index <= 0) return this
        return copy(items = listOf(items[index]) + items.filterIndexed { i, _ -> i != index })
    }

    /** The whole list as the entry should keep it, for editing an entry (2.6d-iii). */
    fun entryPhotos(): List<EntryPhoto> =
        items.map { photo ->
            when (val source = photo.source) {
                is PhotoSource.Stored -> EntryPhoto.Kept(source.id)
                is PhotoSource.Picked -> EntryPhoto.Added(source.data)
            }
        }

    /** The picked photos alone, in order, for an entry being recorded. */
    fun pickedPhotos(): List<ByteArray> = items.mapNotNull { (it.source as? PhotoSource.Picked)?.data }

    companion object {
        const val LIMIT = ProgressEvent.PHOTO_LIMIT

        /** The photos an entry already has, in its order. */
        fun of(storedIDs: List<String>): PhotoDrafts = PhotoDrafts(storedIDs.take(LIMIT).map(PhotoDraft::stored))
    }
}

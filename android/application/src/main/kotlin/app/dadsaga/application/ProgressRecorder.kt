package app.dadsaga.application

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.FamilyMoments
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.canonical
import app.dadsaga.domain.trimmingWhitespacesAndNewlines
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

/**
 * The one way a quest, a boss or a first is recorded: check the content exists, store the event with the dad's note
 * and photos, and say what it changed. A boss counts once per child for each parent, a first once per child for the
 * family (ADR-0065 §3.3): when he already beat the boss with the child, or anyone already captured the first, nothing
 * is stored and the change has no `eventID`. Nothing is kept for the title, so an Undo can take it back (ADR-0055 §3).
 * The entry's author is the stored player (ADR-0065 §5).
 */
internal class ProgressRecorder(
    private val contentRepository: ContentRepository,
    private val progressRepository: ProgressRepository,
    private val profileRepository: ProfileRepository,
    private val photoStore: PhotoStore,
) {
    /**
     * @param unknown what is thrown when the catalog has no such content.
     * @param check a rule of this kind of entry, asked with the content's current id before anything is read or
     *   written for it; what it throws is passed on.
     */
    @Suppress("LongParameterList") // The Swift core's `record(_:childID:date:journal:unknown:check:)`: a parameter
    // object would only wrap the same six.
    suspend fun record(
        kind: ProgressEvent.Kind,
        childID: UUID,
        date: Instant,
        journal: JournalInput,
        unknown: () -> Exception,
        check: (PlayerProfile, ContentCatalog, ProgressEvent.Kind) -> Unit = { _, _, _ -> },
    ): ProgressChange {
        val player = profileRepository.fetchProfile() ?: throw ProgressException(ProgressError.NoProfile)
        val catalog = contentRepository.fetchCatalog()
        // Stored under the content's current id, even when asked by a former one (e.g. an old widget link).
        val canonical = catalog.canonical(kind) ?: throw unknown()
        check(player, catalog, canonical)
        val events = progressRepository.fetchEvents()
        val before = DadProgress.of(player, events, catalog)
        val unchanged = ProgressChange(before, before, eventID = null)
        // The usual repeat stops here, before any photo is written; `addUnlessRecorded` still catches two saves at
        // once.
        val isRecorded =
            when (canonical) {
                is ProgressEvent.Kind.Quest -> false
                is ProgressEvent.Kind.Boss -> canonical.id in before.defeatedBossIDs(childID)
                is ProgressEvent.Kind.First -> canonical.id in FamilyMoments(events, catalog).capturedFirstIDs(childID)
            }
        val event =
            if (isRecorded) {
                null
            } else {
                EventRecorder(progressRepository, photoStore).record(canonical, player.id, childID, date, journal)
            }
        if (event == null) return unchanged
        val recorded = events + event
        val moment =
            if (canonical is ProgressEvent.Kind.First) {
                FamilyMoments(recorded, catalog).moments(childID).firstOrNull { it.eventID == event.id }
            } else {
                null
            }
        return ProgressChange(before, DadProgress.of(player, recorded, catalog), event.id, moment)
    }
}

/**
 * Stores new photos first, then the event; if a photo or the event can't be stored, every photo stored for it is
 * removed again so nothing is orphaned. A removed photo is deleted only once the event no longer points to it
 * (ADR-0042 §1). A write that has started finishes, cancelled or not, so a store
 * that kept the entry never sees its photos deleted (ADR-0087 §4).
 */
internal class EventRecorder(
    private val progressRepository: ProgressRepository,
    private val photoStore: PhotoStore,
) {
    /**
     * Stores the event by [authorID] with the journal. A boss this author already beat with the child, or a first
     * anyone already captured with them, is not stored again: then the result is `null` and no photo is kept.
     */
    suspend fun record(
        kind: ProgressEvent.Kind,
        authorID: UUID,
        childID: UUID,
        date: Instant,
        journal: JournalInput,
    ): ProgressEvent? {
        if (journal.photos.size > ProgressEvent.PHOTO_LIMIT) throw ProgressException(ProgressError.TooManyPhotos)
        return withContext(NonCancellable) {
            val photoIDs = save(journal.photos)
            val event =
                ProgressEvent(
                    authorID = authorID,
                    kind = kind,
                    childID = childID,
                    date = date,
                    note = journal.note.trimmedOrNull(),
                    photoIDs = photoIDs,
                )
            var added = false
            try {
                added =
                    if (kind.countsOncePerChild) {
                        progressRepository.addUnlessRecorded(event)
                    } else {
                        progressRepository.add(event)
                        true
                    }
            } finally {
                if (!added) delete(photoIDs)
            }
            event.takeIf { added }
        }
    }

    /**
     * Saves [event] with a new date, note and photos. Its id, its author, what it was and the child stay the same.
     * Once a photo is being written, the edit finishes, cancelled or not, so a store that saved the entry never sees
     * its new photos deleted (ADR-0087 §4).
     *
     * @param photos every photo it keeps, in order. More than `ProgressEvent.PHOTO_LIMIT`, or a kept id the event
     *   doesn't have (or keeps twice), throws before anything is written.
     */
    suspend fun update(
        event: ProgressEvent,
        date: Instant,
        note: String?,
        photos: List<EntryPhoto>,
    ) {
        if (photos.size > ProgressEvent.PHOTO_LIMIT) throw ProgressException(ProgressError.TooManyPhotos)
        val keptIDs = photos.filterIsInstance<EntryPhoto.Kept>().map { it.id }
        if (keptIDs.toSet().size != keptIDs.size || !event.photoIDs.containsAll(keptIDs)) {
            throw ProgressException(ProgressError.UnknownPhoto)
        }
        withContext(NonCancellable) {
            val addedIDs = mutableListOf<String>()
            val photoIDs = mutableListOf<String>()
            var updated = false
            try {
                for (photo in photos) {
                    when (photo) {
                        is EntryPhoto.Kept -> {
                            photoIDs += photo.id
                        }

                        is EntryPhoto.Added -> {
                            val id = photoStore.save(photo.data)
                            addedIDs += id
                            photoIDs += id
                        }
                    }
                }
                progressRepository.update(event.copy(date = date, note = note.trimmedOrNull(), photoIDs = photoIDs))
                updated = true
            } finally {
                if (!updated) delete(addedIDs)
            }
            delete(event.photoIDs.filterNot { it in photoIDs })
        }
    }

    /** Stores the photos in order. If one can't be stored, the ones already stored are removed again. */
    private suspend fun save(photos: List<ByteArray>): List<String> {
        val ids = mutableListOf<String>()
        var saved = false
        try {
            photos.forEach { ids += photoStore.save(it) }
            saved = true
        } finally {
            if (!saved) delete(ids)
        }
        return ids
    }

    private suspend fun delete(ids: List<String>) {
        ids.forEach { photoStore.delete(it) }
    }
}

/** Trimmed as Foundation trims, or `null` when nothing is left. */
internal fun String?.trimmedOrNull(): String? = this?.trimmingWhitespacesAndNewlines()?.takeIf { it.isNotEmpty() }

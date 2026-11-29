package app.dadsaga.application

import java.time.Duration
import java.time.Instant

/**
 * Deletes photo files that no entry points to, left behind when the app stopped between two writes: starting over
 * erases the store before the photos, saving an entry writes its photos before the entry (ADR-0048 §6). It runs once
 * at launch and shows nothing.
 */
fun interface SweepOrphanPhotosUseCase {
    /** Returns how many files it deleted. */
    suspend fun execute(now: Instant): Int
}

/**
 * A photo lost by mistake can never come back, while an orphan only costs space until the next launch. So it deletes
 * nothing when the saga can't be read or isn't there, and never a file younger than [minimumAge] or without a date.
 */
class DefaultSweepOrphanPhotosUseCase(
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val photoStore: PhotoStore,
    private val minimumAge: Duration = DEFAULT_MINIMUM_AGE,
) : SweepOrphanPhotosUseCase {
    /**
     * The files are listed before the entries are read, so a photo saved with its entry in between is never seen
     * without its entry. Any read that fails throws before anything is deleted. Not in `NonCancellable`: each deletion
     * is whole, and what a cancel leaves is swept at the next launch (ADR-0087 §4).
     */
    override suspend fun execute(now: Instant): Int {
        val photos = photoStore.storedPhotos()
        if (photos.isEmpty() || profileRepository.fetchProfile() == null) return 0
        val referenced = progressRepository.referencedPhotoIDs()
        val cutoff = now - minimumAge
        val orphans =
            photos.filter { photo ->
                val savedAt = photo.savedAt
                savedAt != null && savedAt <= cutoff && photo.id !in referenced
            }
        orphans.forEach { photoStore.delete(it.id) }
        return orphans.size
    }

    companion object {
        /** Covers a save still under way, which may wait for the store to open and migrate, and a clock set by hand. */
        val DEFAULT_MINIMUM_AGE: Duration = Duration.ofHours(24)
    }
}

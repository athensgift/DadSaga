package app.dadsaga.application

import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import java.util.UUID

/**
 * Finds one of the player's own entries, to edit or to remove with its photos: what deleting, undoing and editing
 * share. Each parent edits and removes only what they recorded (ADR-0065 §3.4).
 */
internal class OwnEntries(
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val photoStore: PhotoStore,
) {
    /** An entry of the player's, found among every entry. */
    data class Found(
        val player: PlayerProfile,
        val entry: ProgressEvent,
        val all: List<ProgressEvent>,
    )

    /**
     * The player, the entry and every entry, read once. Throws [ProgressError.UnknownEvent] when the entry isn't
     * there, [ProgressError.NotYourEntry] when another parent recorded it, and [ProgressError.NoProfile] before
     * onboarding.
     */
    suspend fun find(eventID: UUID): Found {
        val player = profileRepository.fetchProfile() ?: refuse(ProgressError.NoProfile)
        val events = progressRepository.fetchEvents()
        val event = events.firstOrNull { it.id == eventID } ?: refuse(ProgressError.UnknownEvent)
        if (event.authorID != player.id) refuse(ProgressError.NotYourEntry)
        return Found(player, event, events)
    }

    /** Runs inside its caller's `NonCancellable` write (ADR-0087 §4). */
    suspend fun remove(event: ProgressEvent) {
        progressRepository.delete(event.id)
        event.photoIDs.forEach { photoStore.delete(it) }
    }

    private fun refuse(error: ProgressError): Nothing = throw ProgressException(error)
}

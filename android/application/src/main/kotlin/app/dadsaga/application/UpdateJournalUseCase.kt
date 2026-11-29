package app.dadsaga.application

import java.util.UUID

/**
 * Adds, changes or removes the note and photos on any of the player's own entries (quest, boss or moment). The date and
 * what it was stay. Another parent's entry throws `ProgressError.NotYourEntry` (ADR-0065 §3.4).
 */
fun interface UpdateJournalUseCase {
    /** @param photos every photo the entry keeps, in order (see [EntryPhoto]). */
    suspend fun execute(
        eventID: UUID,
        note: String?,
        photos: List<EntryPhoto>,
    )
}

class DefaultUpdateJournalUseCase(
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val photoStore: PhotoStore,
) : UpdateJournalUseCase {
    override suspend fun execute(
        eventID: UUID,
        note: String?,
        photos: List<EntryPhoto>,
    ) {
        // Refused before any photo is written.
        val event = OwnEntries(profileRepository, progressRepository, photoStore).find(eventID).entry
        EventRecorder(progressRepository, photoStore).update(event, event.date, note, photos)
    }
}

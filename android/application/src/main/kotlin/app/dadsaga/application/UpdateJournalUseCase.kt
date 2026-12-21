package app.dadsaga.application

import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Adds, changes or removes the date, note and photos on any of the player's own entries (quest, boss or moment). What
 * it was stays. A quest or a boss is dated by the same rule as when it is recorded (`EntryDating`). Another parent's
 * entry throws `ProgressError.NotYourEntry` (ADR-0065 §3.4).
 */
fun interface UpdateJournalUseCase {
    /**
     * @param date the day it happened; the entry's own to leave it where it is.
     * @param photos every photo the entry keeps, in order (see [EntryPhoto]).
     */
    suspend fun execute(
        eventID: UUID,
        date: Instant,
        note: String?,
        photos: List<EntryPhoto>,
        now: Instant,
    )
}

/** @param timeZone read on every edit, so a zone changed while the app runs is the one its days are in. */
class DefaultUpdateJournalUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val photoStore: PhotoStore,
    private val timeZone: () -> ZoneId = ZoneId::systemDefault,
) : UpdateJournalUseCase {
    override suspend fun execute(
        eventID: UUID,
        date: Instant,
        note: String?,
        photos: List<EntryPhoto>,
        now: Instant,
    ) {
        // Refused before any photo is written.
        val found = OwnEntries(profileRepository, progressRepository, photoStore).find(eventID)
        val event = found.entry
        // Not moved, not asked: an entry from before a rule, or of content the app no longer has, keeps its date.
        if (date != event.date) {
            EntryDating(timeZone(), now, current = event.date)
                .check(date, event.kind, event.childID, found.player, contentRepository.fetchCatalog())
        }
        EventRecorder(progressRepository, photoStore).update(event, date, note, photos)
    }
}

package app.dadsaga.application

import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.DadTitle
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Takes back what the dad just recorded, as if he never had (ADR-0055 §3): the entry goes with its photos, and nothing
 * is kept for it. The store keeps a title only before a deletion ([DeleteEventUseCase]), so a title this entry brought
 * goes with it, and its level and gear too. A title card he closed goes back only as far as the title he still holds.
 */
fun interface UndoRecordUseCase {
    /**
     * @param eventID the entry just recorded ([ProgressChange.eventID]). Throws [ProgressError.UnknownEvent] when it
     *   is no longer there.
     * @return the title he holds once the entry is gone, so the screen knows which title cards may come again.
     */
    suspend fun execute(eventID: UUID): DadTitle?
}

class DefaultUndoRecordUseCase(
    private val contentRepository: ContentRepository,
    profileRepository: ProfileRepository,
    progressRepository: ProgressRepository,
    private val standingRepository: StandingRepository,
    photoStore: PhotoStore,
) : UndoRecordUseCase {
    private val remover = OwnEntries(profileRepository, progressRepository, photoStore)

    /**
     * The closed card goes back first, when it is above the title he will hold. If deleting the entry then fails, it
     * is put back as it was, so nothing has changed and the Undo can be tried again. Once the first write has started,
     * nothing is cancelled (ADR-0087 §4).
     */
    override suspend fun execute(eventID: UUID): DadTitle? {
        val (player, event, events) = remover.find(eventID)
        val catalog = contentRepository.fetchCatalog()
        val kept = standingRepository.fetchKept()
        val after = DadProgress.of(player, events.filter { it.id != eventID }, catalog)
        val left = DadStanding.of(after, catalog, kept)
        val seen = left.seenAfterUndo
        return withContext(NonCancellable) {
            seen?.let { standingRepository.markSeen(it.id) }
            var removed = false
            try {
                remover.remove(event)
                removed = true
            } finally {
                // Put back as it was. Its own failure is dropped, as Swift's `try?` drops it: the delete's is thrown.
                val closed = kept.seenTitleID
                if (!removed && seen != null && closed != null) runCatching { standingRepository.markSeen(closed) }
            }
            left.title
        }
    }
}

/**
 * Removes something the dad recorded (a quest, a boss or a moment), with its photos and the XP it gave: deleting an
 * entry from the timeline, or a moment he opened to edit. This is the dad correcting his own log, not the game taking
 * something away (ADR-0006, ADR-0021): badges and moments follow from the events, so they go back to what they would
 * be without this one. His title and its gear never do: the title is kept first (ADR-0055 §3). An Undo right after
 * recording is [UndoRecordUseCase], which keeps nothing. Only his own entries: another parent's throws
 * [ProgressError.NotYourEntry] (ADR-0065 §3.4).
 */
fun interface DeleteEventUseCase {
    suspend fun execute(eventID: UUID)
}

class DefaultDeleteEventUseCase(
    contentRepository: ContentRepository,
    profileRepository: ProfileRepository,
    progressRepository: ProgressRepository,
    standingRepository: StandingRepository,
    photoStore: PhotoStore,
) : DeleteEventUseCase {
    private val remover = OwnEntries(profileRepository, progressRepository, photoStore)
    private val keeper = TitleKeeper(contentRepository, standingRepository)

    override suspend fun execute(eventID: UUID) {
        val found = remover.find(eventID)
        // What he holds is kept first, so the deletion never lowers his title. If the write fails, nothing is deleted.
        keeper.keepHeldTitle(found.player, found.all) { remover.remove(found.entry) }
    }
}

/** The dad closed the card for a new title: it stays closed, across launches, until a higher title (ADR-0055 §6). */
fun interface MarkTitleSeenUseCase {
    suspend fun execute(titleID: String)
}

class DefaultMarkTitleSeenUseCase(
    private val standingRepository: StandingRepository,
) : MarkTitleSeenUseCase {
    override suspend fun execute(titleID: String) {
        standingRepository.markSeen(titleID)
    }
}

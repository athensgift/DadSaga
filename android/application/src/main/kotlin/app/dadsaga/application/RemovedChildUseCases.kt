package app.dadsaga.application

import java.time.Instant
import java.util.UUID

/**
 * Brings a removed child back into the family, in their place, with every entry (ADR-0065 §4). Bringing back is
 * adding: refused with `ProfileValidationError.TooManyChildren` while the family holds `PlayerProfile.MAX_CHILDREN` or
 * more, and with [ProfileEditError.NotRemoved] for a child who isn't removed. The store refuses both, in its own
 * write, against the family as it is then (ADR-0068 §3). It changes no one's standing: their entries counted for
 * their author all along (ADR-0006 §2).
 */
fun interface BringBackChildUseCase {
    suspend fun execute(childID: UUID)
}

class DefaultBringBackChildUseCase(
    private val profileRepository: ProfileRepository,
) : BringBackChildUseCase {
    override suspend fun execute(childID: UUID) {
        profileRepository.fetchProfile() ?: throw ProfileEditException(ProfileEditError.NoProfile)
        profileRepository.bringBack(childID)
    }
}

/**
 * Deletes a removed child for good: the child, every entry with them, whoever recorded it, and their photos
 * (ADR-0065 §4), no note names them (from 3.1a), and the answers to their film offers are forgotten (ADR-0078 §3,
 * from 4.1b). The one way a
 * child and their entries go. Those entries' XP and skill marks go, as a deletion's do; the player's title is kept
 * first (ADR-0055 §3), so if keeping it fails nothing is deleted. Only this phone's player's title is kept here.
 */
fun interface DeleteChildForGoodUseCase {
    /** @param date the day the weekly reminder is renewed from (3.1a); taken now so callers never change. */
    suspend fun execute(
        childID: UUID,
        date: Instant,
    )
}

/** The film's answers (4.1b) and the weekly reminder (3.1a) join the constructor in the Swift core's order. */
class DefaultDeleteChildForGoodUseCase(
    contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    standingRepository: StandingRepository,
    private val photoStore: PhotoStore,
) : DeleteChildForGoodUseCase {
    private val keeper = TitleKeeper(contentRepository, standingRepository)

    /** Once the title is being kept, the deletion and its photos finish, cancelled or not (ADR-0087 §4). */
    override suspend fun execute(
        childID: UUID,
        date: Instant,
    ) {
        val player = profileRepository.fetchProfile() ?: refuse(ProfileEditError.NoProfile)
        // Checked before anything is kept, so a refusal writes nothing; Data checks again in its own turn.
        if (player.removedChildren.none { it.id == childID }) refuse(ProfileEditError.NotRemoved)
        val events = progressRepository.fetchEvents()
        keeper.keepHeldTitle(player, events) {
            val photoIDs = profileRepository.deleteForGood(childID)
            // 4.1b: the film's answers are forgotten here, after the rows, so a deletion that fails forgets nothing.
            // 3.1a: the weekly reminder is renewed from `date`.
            // After the rows: a kill in between leaves files the orphan sweep removes (ADR-0048 §6).
            photoIDs.forEach { photoStore.delete(it) }
        }
    }

    private fun refuse(error: ProfileEditError): Nothing = throw ProfileEditException(error)
}

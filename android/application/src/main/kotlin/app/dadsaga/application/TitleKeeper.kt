package app.dadsaga.application

import app.dadsaga.domain.DadProgress
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Keeps the title the player holds before entries go for good, so a deletion never lowers it (ADR-0055 §3): what
 * deleting an entry and deleting a child for good share. Asks only when it would raise the kept one; the store compares
 * again with what it keeps by then.
 */
internal class TitleKeeper(
    private val contentRepository: ContentRepository,
    private val standingRepository: StandingRepository,
) {
    /**
     * Keeps the title [player] holds with [events], then runs [removal]. From the keep on nothing is cancelled: a
     * deletion that has started finishes (ADR-0087 §4). If the keep fails, [removal] never runs.
     */
    suspend fun keepHeldTitle(
        player: PlayerProfile,
        events: List<ProgressEvent>,
        removal: suspend () -> Unit,
    ) {
        val catalog = contentRepository.fetchCatalog()
        val standing =
            DadStanding.of(DadProgress.of(player, events, catalog), catalog, standingRepository.fetchKept())
        withContext(NonCancellable) {
            standing.titleToKeep?.let { standingRepository.keep(it.id, catalog) }
            removal()
        }
    }
}

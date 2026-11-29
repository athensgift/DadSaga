package app.dadsaga.application

import app.dadsaga.domain.Timeline
import app.dadsaga.domain.TimelineEntry

/** Everything the family has done, newest first. */
fun interface GetTimelineUseCase {
    suspend fun execute(): List<TimelineEntry>
}

/**
 * Only the family's entries: a child removed from the family (ADR-0065 §4), or with no row, leaves the timeline with
 * their entries, which still count for their author. No saga, no entries. The catalog is read first, as the Swift core
 * awaits it first (ADR-0087 §7).
 */
class DefaultGetTimelineUseCase(
    private val contentRepository: ContentRepository,
    private val wholeSaga: WholeSagaRepository,
) : GetTimelineUseCase {
    override suspend fun execute(): List<TimelineEntry> {
        val catalog = contentRepository.fetchCatalog()
        val saga = wholeSaga.readAll() ?: return emptyList()
        val family = saga.profile.children.mapTo(HashSet()) { it.id }
        return Timeline.entries(saga.events, catalog).filter { it.childID in family }
    }
}

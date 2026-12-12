package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.Timeline
import app.dadsaga.domain.TimelineEntry

/**
 * What the timeline screen shows, from one read of the saga (ADR-0028 §1): the family's children, in the profile's
 * order, for the filters, and everything they have done, newest first.
 */
data class FamilyTimeline(
    val children: List<Child>,
    val entries: List<TimelineEntry>,
)

/** The family's children and everything they have done. */
fun interface GetTimelineUseCase {
    suspend fun execute(): FamilyTimeline
}

/**
 * Only the family's entries: a child removed from the family (ADR-0065 §4), or with no row, leaves the timeline with
 * their entries, which still count for their author. No saga, no children and no entries. The catalog is read first,
 * as the Swift core awaits it first (ADR-0087 §7).
 */
class DefaultGetTimelineUseCase(
    private val contentRepository: ContentRepository,
    private val wholeSaga: WholeSagaRepository,
) : GetTimelineUseCase {
    override suspend fun execute(): FamilyTimeline {
        val catalog = contentRepository.fetchCatalog()
        val saga = wholeSaga.readAll() ?: return FamilyTimeline(emptyList(), emptyList())
        val children = saga.profile.children
        val family = children.mapTo(HashSet()) { it.id }
        return FamilyTimeline(children, Timeline.entries(saga.events, catalog).filter { it.childID in family })
    }
}

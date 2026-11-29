package app.dadsaga.domain

import java.util.UUID

/**
 * The firsts the family captured, from every entry, whoever recorded it. Pure and deterministic.
 *
 * A first is what a child does (ADR-0065 §3.2, §3.3): captured once per child, by whichever parent was there. When
 * both parents captured it, the earlier capture is the child's moment, by the instant each says it happened (so a
 * parent who changes that day can change which one it is); the other entry stays in the timeline.
 */
class FamilyMoments(
    events: List<ProgressEvent>,
    catalog: ContentCatalog,
) {
    private val momentsByChild: Map<UUID, List<CapturedMoment>> =
        Timeline
            .familyEntries(events, catalog)
            .mapNotNull { entry ->
                val first = (entry.kind as? TimelineEntry.Kind.First)?.first ?: return@mapNotNull null
                entry.childID to CapturedMoment(entry.id, entry.authorID, first, entry.date, entry.note, entry.photoIDs)
            }.groupBy({ it.first }, { it.second })

    /** The firsts captured with the child, by anyone. */
    fun capturedFirstIDs(childID: UUID): Set<String> = momentsByChild[childID].orEmpty().map { it.first.id }.toSet()

    /**
     * The child's legendary moments, newest first. Moments at one instant keep the oldest-first order, as Swift's
     * stable sort does: the timeline lists the same two the other way round.
     */
    fun moments(childID: UUID): List<CapturedMoment> = momentsByChild[childID].orEmpty().sortedByDescending { it.date }

    override fun equals(other: Any?): Boolean = other is FamilyMoments && momentsByChild == other.momentsByChild

    override fun hashCode(): Int = momentsByChild.hashCode()
}

package app.dadsaga.domain

import java.time.Instant
import java.util.UUID

/** Something that happened, as shown in the timeline: a quest done, a boss beaten or a first captured. */
data class TimelineEntry(
    /** The event it comes from. */
    val id: UUID,
    /** The parent who recorded it ([ProgressEvent.authorID]). */
    val authorID: UUID,
    val kind: Kind,
    val childID: UUID,
    val date: Instant,
    val note: String?,
    /** In the dad's order; the first is the cover. */
    val photoIDs: List<String>,
) {
    sealed interface Kind {
        data class Quest(
            val quest: app.dadsaga.domain.Quest,
        ) : Kind

        data class Boss(
            val boss: BossFight,
        ) : Kind

        data class First(
            val first: FirstMoment,
        ) : Kind
    }

    val coverPhotoID: String? get() = photoIDs.firstOrNull()

    val xp: Int
        get() =
            when (kind) {
                is Kind.Quest -> kind.quest.xp
                is Kind.Boss -> kind.boss.xp
                is Kind.First -> kind.first.xp
            }
}

/**
 * The family's history, derived from progress events. Pure and deterministic.
 *
 * The one place that decides which events count, and for whom (ADR-0065 §3). Unknown content is skipped (e.g. removed
 * in an update), and an id from before a rename counts as the content's current id. The timeline lists every entry
 * of a card the content knows, whoever recorded it. A parent's standing counts a quest every time and a boss or a
 * first once per child for that parent ([countedEntries], which `DadProgress` reads), so the timeline may list an
 * entry that counts for nothing. The family's story counts a first once per child, whoever captured it
 * ([familyEntries]).
 */
object Timeline {
    /** Newest first: every entry of a card the content knows, whoever recorded it. */
    fun entries(
        events: List<ProgressEvent>,
        catalog: ContentCatalog,
    ): List<TimelineEntry> = known(events, catalog).asReversed().toList()

    /**
     * Oldest first: what counts for each parent's standing. A quest every time, a boss or a first once per child for
     * each author, the earlier.
     */
    internal fun countedEntries(
        events: List<ProgressEvent>,
        catalog: ContentCatalog,
    ): List<TimelineEntry> {
        val counted = HashSet<Once>()
        return known(events, catalog).filter { entry ->
            val content = entry.oncePerChildContent ?: return@filter true
            counted.add(Once(entry.childID, entry.authorID, content))
        }
    }

    /**
     * Oldest first: the family's story, for the film and its occasions. A quest every time, a boss once per child for
     * each parent who beat it (a boss is what a parent does), and a first once per child, the earlier capture,
     * whoever captured it (a first is what a child does, ADR-0065 §3.3).
     */
    internal fun familyEntries(
        events: List<ProgressEvent>,
        catalog: ContentCatalog,
    ): List<TimelineEntry> {
        val counted = HashSet<Once>()
        return countedEntries(events, catalog).filter { entry ->
            val kind = entry.kind as? TimelineEntry.Kind.First ?: return@filter true
            counted.add(Once(entry.childID, null, ProgressEvent.Kind.First(kind.first.id)))
        }
    }

    /**
     * Oldest first, by the instant it happened, then by [uuidString], so every phone of the family picks the same
     * earlier entry: every event whose content the content knows, under its current id (ADR-0048 §5).
     *
     * Never `thenBy { it.id }`: Java's `UUID.compareTo` compares two signed halves, so `F0…` would sort before `0A…`.
     */
    private fun known(
        events: List<ProgressEvent>,
        catalog: ContentCatalog,
    ): List<TimelineEntry> =
        events
            .sortedWith(compareBy<ProgressEvent> { it.date }.thenBy { it.id.uuidString })
            .mapNotNull { event ->
                val kind =
                    when (val recorded = event.kind) {
                        is ProgressEvent.Kind.Quest -> catalog.quest(recorded.id)?.let(TimelineEntry.Kind::Quest)
                        is ProgressEvent.Kind.Boss -> catalog.boss(recorded.id)?.let(TimelineEntry.Kind::Boss)
                        is ProgressEvent.Kind.First -> catalog.first(recorded.id)?.let(TimelineEntry.Kind::First)
                    } ?: return@mapNotNull null
                TimelineEntry(event.id, event.authorID, kind, event.childID, event.date, event.note, event.photoIDs)
            }

    /** The entry's card under its current id when it counts once per child; `null` for a quest. */
    private val TimelineEntry.oncePerChildContent: ProgressEvent.Kind?
        get() =
            when (kind) {
                is TimelineEntry.Kind.Quest -> null
                is TimelineEntry.Kind.Boss -> ProgressEvent.Kind.Boss(kind.boss.id)
                is TimelineEntry.Kind.First -> ProgressEvent.Kind.First(kind.first.id)
            }

    /** One boss or first with one child, for one author, or for the family when [authorID] is `null`. */
    private data class Once(
        val childID: UUID,
        val authorID: UUID?,
        val content: ProgressEvent.Kind,
    )
}

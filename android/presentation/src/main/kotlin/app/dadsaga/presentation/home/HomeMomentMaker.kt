package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.Child
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.UnlockRules
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.EntryDateDraft
import app.dadsaga.presentation.shared.MomentDeletionPrompt
import app.dadsaga.presentation.shared.bilingual
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * A first's sheet from the overview home last showed (ADR-0104 §1, §2), iOS's `MomentsFormatter.capture`, `newPage`
 * and `details`. Pure.
 */
object HomeMomentMaker {
    /** "👣 First steps": a page's title and a card's. */
    fun title(first: FirstMoment): LocalizedText =
        LocalizedText.Joined(listOf(LocalizedText.Verbatim(first.emoji), first.title.bilingual()), " ")

    /** The firsts offered at the age of the child home shows (ADR-0053 §3), in order, minus those captured. */
    fun firsts(overview: HomeOverview): List<FirstMoment> {
        val captured = overview.moments.capturedFirstIDs(overview.child.id)
        return UnlockRules.firsts(overview.catalog, overview.adventure.age).filter { it.id !in captured }
    }

    /** The grid for a new first, for the child home shows; its id is the sheet's for its whole life. */
    fun capture(
        overview: HomeOverview,
        id: String = UUID.randomUUID().toString(),
    ): MomentCapture =
        MomentCapture(
            id = id,
            childID = overview.child.id,
            title = LocalizedText.Verbatim(overview.child.name),
            step = MomentStep.Choice(firsts(overview).map { MomentOption(it.id, it.emoji, it.title.bilingual()) }),
        )

    /**
     * A recorded first of the child home shows, opened at its page as the sheet's root; `null` when it isn't one (gone
     * meanwhile, or another child's).
     */
    fun edit(
        overview: HomeOverview,
        momentID: UUID,
        now: Instant,
        zone: ZoneId,
        id: String = UUID.randomUUID().toString(),
    ): MomentCapture? {
        val child = overview.child
        val moment = overview.moments.moments(child.id).firstOrNull { it.eventID == momentID } ?: return null
        return MomentCapture(id, child.id, LocalizedText.Verbatim(child.name), details(moment, child, now, zone))
    }

    /** A first's page before it is recorded: dated now, from its earliest day, its photos free to date it. */
    fun newPage(
        first: FirstMoment,
        child: Child,
        now: Instant,
        zone: ZoneId,
    ): MomentStep.Details =
        page(
            MomentEntry.New(first.id),
            first,
            opened = now,
            note = "",
            photoIDs = emptyList(),
            earliest = earliest(first, child, now, zone),
            now = now,
            zone = zone,
        )

    /**
     * A recorded first's page: its range from the earlier of its earliest day and its own date; its photos date it only
     * while it has none (ADR-0101 §1).
     */
    fun details(
        moment: CapturedMoment,
        child: Child,
        now: Instant,
        zone: ZoneId,
    ): MomentStep.Details =
        page(
            MomentEntry.Recorded(
                moment.eventID,
                MomentDeletionPrompt.of(hasPhotos = moment.photoIDs.isNotEmpty(), hasNote = moment.note != null),
            ),
            moment.first,
            opened = moment.date,
            note = moment.note.orEmpty(),
            photoIDs = moment.photoIDs,
            earliest = minOf(earliest(moment.first, child, now, zone), moment.date),
            now = now,
            zone = zone,
        )

    @Suppress("LongParameterList") // iOS's `page(_:first:date:note:photoIDs:earliestDate:now:)`, with the zone.
    private fun page(
        entry: MomentEntry,
        first: FirstMoment,
        opened: Instant,
        note: String,
        photoIDs: List<String>,
        earliest: Instant,
        now: Instant,
        zone: ZoneId,
    ): MomentStep.Details =
        MomentStep.Details(
            MomentPage(
                entry = entry,
                title = title(first),
                openedNote = note,
                photoIDs = photoIDs,
                earliestDay =
                    earliest.takeUnless { it == EntryDateDraft.DISTANT_PAST }?.atZone(zone)?.toLocalDate(),
                latestDay = now.atZone(zone).toLocalDate(),
                zone = zone,
            ),
            EntryDateDraft(opened, earliest..now, photosMayDate = photoIDs.isEmpty()),
        )

    /** The start of the first's earliest day (`UnlockRules.earliestDay`); unbounded for a first before birth. */
    private fun earliest(
        first: FirstMoment,
        child: Child,
        now: Instant,
        zone: ZoneId,
    ): Instant =
        UnlockRules.earliestDay(first, child, CalendarDay.of(now, zone))?.start(zone) ?: EntryDateDraft.DISTANT_PAST
}

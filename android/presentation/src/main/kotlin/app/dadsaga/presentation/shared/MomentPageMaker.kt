package app.dadsaga.presentation.shared

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.Child
import app.dadsaga.domain.DateInterval
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.UnlockRules
import app.dadsaga.localization.LocalizedText
import java.time.Instant
import java.time.ZoneId

/** A first's page and its date as the photos and the dad set it: what home's sheet and the timeline's editor open. */
data class MomentDetails(
    val page: MomentPage,
    val date: EntryDateDraft,
)

/**
 * A first's page, new or recorded (ADR-0104 §2, ADR-0105 §4), iOS's `MomentsFormatter.newPage` and `details`, shared by
 * home and the timeline. Pure.
 */
object MomentPageMaker {
    /** "👣 First steps": a page's title and a card's. */
    fun title(first: FirstMoment): LocalizedText =
        LocalizedText.Joined(listOf(LocalizedText.Verbatim(first.emoji), first.title.bilingual()), " ")

    /** A first's page before it is recorded: dated now, from its earliest day, its photos free to date it. */
    fun newPage(
        first: FirstMoment,
        child: Child,
        now: Instant,
        zone: ZoneId,
    ): MomentDetails =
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
    fun recorded(
        moment: CapturedMoment,
        child: Child,
        now: Instant,
        zone: ZoneId,
    ): MomentDetails =
        page(
            MomentEntry.Recorded(
                moment.eventID,
                EntryDeletionPrompt.of(hasPhotos = moment.photoIDs.isNotEmpty(), hasNote = moment.note != null),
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
    ): MomentDetails =
        MomentDetails(
            MomentPage(
                entry = entry,
                title = title(first),
                openedNote = note,
                photoIDs = photoIDs,
                earliestDay =
                    earliest.takeUnless { it == DateInterval.DISTANT_PAST }?.atZone(zone)?.toLocalDate(),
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
        UnlockRules.earliestDay(first.isBeforeBirth, child, CalendarDay.of(now, zone))?.start(zone)
            ?: DateInterval.DISTANT_PAST
}

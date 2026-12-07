package app.dadsaga.presentation.shared

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * An entry's date while its page is open, when its photos may set it (ADR-0101), iOS's `EntryDateDraft`: the earliest
 * time a picked photo says it was taken, inside the date row's range, until the dad sets the day himself. Derived from
 * the photos, never written by them: removing that photo gives the next earliest, or the date the page opened with.
 *
 * @property opened the date the page opened with.
 * @property range the date row's range: a photo outside it is not of this entry, and is passed over, never clamped
 *   (ADR-0101 §3).
 * @property photosMayDate whether the photos may set the date at all: not for an entry that already has photos (§1).
 * @property setByHand the date the dad set in this page; it wins over every photo.
 */
data class EntryDateDraft(
    val opened: Instant,
    val range: ClosedRange<Instant>,
    val photosMayDate: Boolean,
    val setByHand: Instant? = null,
) {
    /**
     * Whether a photo picked now should have its taken time read (ADR-0103 §5, "only when asked"): not once the dad set
     * the day himself, as nothing would read it (ADR-0103, "2.6d-iii, as built" D6).
     */
    val mayReadPhotos: Boolean get() = photosMayDate && setByHand == null

    /** The date the entry will be saved with. */
    fun date(photos: PhotoDrafts): Instant = setByHand ?: photoDate(photos) ?: opened

    /** Whether the date to save differs from the one the entry opened with: a change to keep, or to ask about. */
    fun hasMoved(photos: PhotoDrafts): Boolean = date(photos) != opened

    /** Whether the date shown is a photo's, so the row can say so. */
    fun isFromPhoto(photos: PhotoDrafts): Boolean = setByHand == null && photoDate(photos) != null

    /**
     * The dad chose [day] in the date row: that day at the opened date's time of day in [zone] (a clock change's gap
     * moves it forward), kept inside the range, so today on a recorded first never gives a future time (ADR-0103,
     * "2.6d-iii, as built" D1). The photos never change it again.
     */
    fun withHandSet(
        day: LocalDate,
        zone: ZoneId,
    ): EntryDateDraft {
        val time = opened.atZone(zone).toLocalTime()
        val chosen = ZonedDateTime.ofLocal(day.atTime(time), zone, null).toInstant()
        return copy(setByHand = chosen.coerceIn(range.start, range.endInclusive))
    }

    private fun photoDate(photos: PhotoDrafts): Instant? {
        if (!photosMayDate) return null
        return photos.items
            .mapNotNull { it.takenAt }
            .filter { it in range }
            .minOrNull()
    }

    companion object {
        /**
         * Swift's `.distantPast`, the lower bound of a first before birth. Not `Instant.MIN`, which overflows `atZone`.
         */
        val DISTANT_PAST: Instant = Instant.parse("0001-01-01T00:00:00Z")
    }
}

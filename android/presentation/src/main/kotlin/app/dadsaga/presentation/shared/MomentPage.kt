package app.dadsaga.presentation.shared

import app.dadsaga.localization.LocalizedText
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * A first's page (ADR-0104 §2, shared by home and the timeline: ADR-0105 §4), iOS's `MomentDetails`: its photos, note
 * and date, and Save. No heading, no line, no XP.
 *
 * @property title "👣 First steps".
 * @property openedNote the note it opened with: empty for a new first.
 * @property photoIDs the photos it opened with: none for a new first.
 * @property earliestDay the first day the date row offers; `null` for a first before birth, which has no bound.
 * @property latestDay today, the last day the date row offers.
 * @property zone the zone the page's days are read in.
 */
data class MomentPage(
    val entry: MomentEntry,
    val title: LocalizedText,
    val openedNote: String,
    val photoIDs: List<String>,
    val earliestDay: LocalDate?,
    val latestDay: LocalDate,
    val zone: ZoneId,
)

/** Whether a first's page records a new first or changes a recorded one. */
sealed interface MomentEntry {
    /** Recorded by the page's Save, with its XP. No Delete. */
    data class New(
        val firstID: String,
    ) : MomentEntry

    /** Changed by Save; Delete asks [deletion] first. */
    data class Recorded(
        val momentID: UUID,
        val deletion: EntryDeletionPrompt,
    ) : MomentEntry
}

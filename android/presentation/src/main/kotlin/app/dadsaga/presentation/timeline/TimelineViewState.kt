package app.dadsaga.presentation.timeline

import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.EntryDateWindow
import app.dadsaga.presentation.shared.EntryDeletionPrompt
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.MomentDetails
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * What the timeline shows (ADR-0105 §3), iOS's `TimelineViewState` and the view model's published fields: plain values
 * and [LocalizedText], never a Domain type or a resolved string. The fixed labels ("Timeline", "No memories yet",
 * "All") are read where they are drawn. No XP, no count, no streak anywhere (ADR-0006, ADR-0055 §7).
 */
sealed interface TimelineViewState {
    /** The editor saves, or holds changes the dad hasn't saved: a link waits (ADR-0050 §4). */
    val holdsLinks: Boolean get() = this is Loaded && (isSaving || editor?.hasUnsavedChanges == true)

    data object Loading : TimelineViewState

    /**
     * @property editor the entry open to edit, while its sheet is open.
     * @property deletion "Delete from the timeline?" while the dad decides.
     * @property alert a deletion's failure, with no editor open: "Couldn't delete. Please try again."
     * @property isSaving a write is under way: the editor neither changes nor closes.
     */
    data class Loaded(
        val content: TimelineContent,
        val editor: TimelineEditor? = null,
        val deletion: PendingDeletion? = null,
        val alert: LocalizedText? = null,
        val isSaving: Boolean = false,
    ) : TimelineViewState

    data class Failed(
        val message: LocalizedText,
        val retry: LocalizedText,
    ) : TimelineViewState
}

/**
 * The family's history, newest first, by month.
 *
 * @property filters "All", then each child, only with several children; none with one.
 * @property selectedFilter the child shown, `null` for everyone.
 * @property filmTitle "Make a film" beside the title while something is shown (ADR-0037 §6), else `null`.
 */
data class TimelineContent(
    val filters: List<TimelineFilter>,
    val selectedFilter: UUID?,
    val sections: List<TimelineSection>,
    val filmTitle: LocalizedText? = null,
)

/** A filter chip: `null` is "All". */
data class TimelineFilter(
    val id: UUID?,
    val title: LocalizedText,
)

/** One month: [id] is "2026-11" in the phone's zone, [title] "November 2026". */
data class TimelineSection(
    val id: String,
    val title: LocalizedText,
    val items: List<TimelineItem>,
)

/**
 * One entry's row.
 *
 * @property subtitle the child (several children, "All"), the day, then the note, or a boss's badge and its note.
 * @property symbol the quest's skill, [CardSymbol.BOSS], or [CardSymbol.STAR] for a first.
 * @property photoCount "2 photos", `null` with none.
 */
data class TimelineItem(
    val id: UUID,
    val kind: Kind,
    val title: LocalizedText,
    val subtitle: LocalizedText,
    val symbol: CardSymbol,
    val photoIDs: List<String>,
    val photoCount: LocalizedText?,
) {
    enum class Kind { QUEST, BOSS, MOMENT }
}

/**
 * The entry open to edit: a quest's or a boss's date, note and photos, or a first's own page (ADR-0104 §2).
 *
 * @property error why the last save or delete failed, shown in the sheet.
 * @property isAskingToDiscard a close while the draft holds changes: Discard or Keep editing.
 */
data class TimelineEditor(
    val page: EditorPage,
    val journal: JournalDraft,
    val error: LocalizedText? = null,
    val isAskingToDiscard: Boolean = false,
) {
    /** Whether closing would lose something: the note or photos, or the date. */
    val hasUnsavedChanges: Boolean
        get() =
            journal.hasUnsavedChanges ||
                (page as? EditorPage.Journal)?.hasMoved == true ||
                (page as? EditorPage.Moment)?.details?.date?.hasMoved(journal.photos) == true
}

/** What the editor shows above the note and photos. */
sealed interface EditorPage {
    /**
     * A quest's or a boss's entry: its title, then its date, note and photos (ADR-0147).
     *
     * @property opened when it was recorded: a save that leaves the day alone keeps it to the minute.
     * @property openedDay the day it opened on, which [day] starts as.
     * @property window the days it can move to, its own among them.
     * @property day the day the date row shows.
     */
    data class Journal(
        val entryID: UUID,
        val title: LocalizedText,
        val opened: Instant,
        val openedDay: LocalDate,
        val window: EntryDateWindow,
        val day: LocalDate = openedDay,
    ) : EditorPage {
        /** Whether the dad moved the date in this editor. */
        val hasMoved: Boolean get() = day != openedDay
    }

    /** A first's own page, with its date and Delete. */
    data class Moment(
        val details: MomentDetails,
    ) : EditorPage
}

/** The entry "Delete from the timeline?" asks about. */
data class PendingDeletion(
    val id: UUID,
    val prompt: EntryDeletionPrompt,
)

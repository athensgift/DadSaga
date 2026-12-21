package app.dadsaga.presentation.timeline

import app.dadsaga.presentation.shared.MomentPageActions
import java.time.LocalDate
import java.util.UUID

/**
 * What the timeline's screen does (ADR-0105 §3), so its device tests pass a recorder; the editor's note and photos are
 * `JournalActions`, a first's page [MomentPageActions].
 */
@Suppress("TooManyFunctions") // One per thing the dad does on the timeline, as iOS's view calls its view model.
interface TimelineActions : MomentPageActions {
    /** "Try again", after the timeline failed to load. */
    fun retry()

    /** A filter chip: a child, or `null` for "All". */
    fun select(filter: UUID?)

    /** A row's tap: its note and photos, or a first's page, open to edit. */
    fun edit(id: UUID)

    /** Close, the scrim or a swipe: closes, or asks first if the draft holds changes. */
    fun dismissEditor()

    /** "Discard" in the unsaved-changes question: the editor closes, its changes lost. */
    fun discardChanges()

    /** "Keep editing" in the unsaved-changes question. */
    fun keepEditing()

    /** Save in a quest's or a boss's editor. */
    fun saveJournal()

    /** The date row of a quest's or a boss's editor: the day it happened (ADR-0147). */
    fun setJournalDay(day: LocalDate)

    /** A row's Delete: asks first, saying what goes with it. */
    fun requestDeletion(id: UUID)

    fun cancelDeletion()

    /** "Delete" in the question; takes the id, as the question may have closed. */
    fun confirmDeletion(id: UUID)

    /** "OK" on a deletion's failure. */
    fun dismissAlert()

    /** "Make a film": the film of the child the timeline is filtered to, or the first child's (ADR-0037 §6). */
    fun makeFilm()
}

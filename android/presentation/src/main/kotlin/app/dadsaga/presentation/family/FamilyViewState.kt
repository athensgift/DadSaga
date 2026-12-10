package app.dadsaga.presentation.family

import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.ChildCardState
import java.time.LocalDate
import java.util.UUID

/** "My family" (ADR-0108 §8): reading, failed, or the family as the dad edits it. */
sealed interface FamilyViewState {
    /** The family saves, or holds changes the dad hasn't saved: a link waits (ADR-0050 §4). */
    val holdsLinks: Boolean get() = this is Loaded && (form.isSaving || form.hasUnsavedChanges)

    data object Loading : FamilyViewState

    /** No profile, or the family failed to load. No "Try again", as iOS: going back and in reads again. */
    data class Failed(
        val message: LocalizedText,
    ) : FamilyViewState

    data class Loaded(
        val form: FamilyForm,
    ) : FamilyViewState
}

/**
 * The family as the dad edits it: plain values and `:heroart`'s enums, never Domain types (ADR-0097 §3). The fixed
 * labels aren't here: the screen reads them from `Strings` where it draws them.
 *
 * @property latestBirthDay today: a child can't be born after it.
 * @property removed the children removed from the family, to bring back or delete for good; empty, no section.
 * @property isFamilyFull four in the family, on screen or stored: "Bring back" gives way to a line that says so.
 * @property canBringBack bringing back is adding (ADR-0065 §4): the family has room and nothing is saving.
 * @property hasUnsavedChanges leaving would lose something, so Back asks first.
 * @property isSaving a save or an act is under way: Back, Save and the acts wait.
 * @property deletion the question asked before a removed child is deleted for good.
 * @property isAskingToDiscard Back was pressed with unsaved changes: discard, keep editing, or save.
 */
data class FamilyForm(
    val children: List<ChildCardState>,
    val canAddChild: Boolean,
    val canRemoveChild: Boolean,
    val hasPartner: Boolean,
    val latestBirthDay: LocalDate,
    val removed: List<RemovedChildRow>,
    val isFamilyFull: Boolean,
    val canBringBack: Boolean,
    val canSave: Boolean,
    val hasUnsavedChanges: Boolean,
    val isSaving: Boolean,
    val error: LocalizedText?,
    val deletion: DeletionPrompt?,
    val isAskingToDiscard: Boolean,
)

/**
 * A child removed from the family: the name only, no figure, date or count (ADR-0065 §4, ADR-0006).
 *
 * @property bringBackLabel and [deleteLabel] name the buttons for TalkBack, with the child's name.
 */
data class RemovedChildRow(
    val id: UUID,
    val name: String,
    val bringBackLabel: LocalizedText,
    val deleteLabel: LocalizedText,
)

/** "Delete … for good?", naming the child and nothing else: no counts of what goes (ADR-0065 §4). */
data class DeletionPrompt(
    val id: UUID,
    val title: LocalizedText,
    val message: LocalizedText,
)

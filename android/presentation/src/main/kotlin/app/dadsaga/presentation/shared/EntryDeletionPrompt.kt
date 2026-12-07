package app.dadsaga.presentation.shared

import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings

/**
 * "Delete from the timeline?" for an entry, the same wherever it is asked (ADR-0100 §14, ADR-0105 §4), iOS's
 * `DeletionPrompt.entry`: what goes with it, then that his title stays, and for a boss that its badge goes.
 * "Delete" and "Cancel" are read where drawn.
 */
data class EntryDeletionPrompt(
    val title: LocalizedText,
    val message: LocalizedText,
) {
    companion object {
        fun of(
            hasPhotos: Boolean,
            hasNote: Boolean,
            isBoss: Boolean = false,
        ): EntryDeletionPrompt {
            val journal =
                when {
                    hasPhotos && hasNote -> Strings.deleteEntryPhotosNoteWarning
                    hasPhotos -> Strings.deleteEntryPhotosWarning
                    hasNote -> Strings.deleteEntryNoteWarning
                    else -> null
                }
            return EntryDeletionPrompt(
                title = Strings.deleteFromTimelineQuestion,
                message =
                    LocalizedText.Joined(
                        listOfNotNull(journal, if (isBoss) Strings.badgeRemovedWarning else Strings.titleKeptNote),
                        " ",
                    ),
            )
        }
    }
}

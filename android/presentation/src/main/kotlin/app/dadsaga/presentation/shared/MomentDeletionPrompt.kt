package app.dadsaga.presentation.shared

import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings

/**
 * "Delete from the timeline?" for a recorded first (ADR-0100 §14), iOS's `DeletionPrompt.entry`: what goes with it,
 * then that his title stays. "Delete" and "Cancel" are read where drawn.
 */
data class MomentDeletionPrompt(
    val title: LocalizedText,
    val message: LocalizedText,
) {
    companion object {
        fun of(
            hasPhotos: Boolean,
            hasNote: Boolean,
        ): MomentDeletionPrompt {
            val journal =
                when {
                    hasPhotos && hasNote -> Strings.deleteEntryPhotosNoteWarning
                    hasPhotos -> Strings.deleteEntryPhotosWarning
                    hasNote -> Strings.deleteEntryNoteWarning
                    else -> null
                }
            return MomentDeletionPrompt(
                title = Strings.deleteFromTimelineQuestion,
                message = LocalizedText.Joined(listOfNotNull(journal, Strings.titleKeptNote), " "),
            )
        }
    }
}

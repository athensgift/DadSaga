import DesignSystem
import SwiftUI

/// A legendary moment's sheet: step 1 to choose the first and when, step 2 for photos and a few words (ADR-0042 §5).
/// One sheet for both, so moving on never closes and reopens it.
struct MomentSheet: View {
    let capture: MomentCapture
    let errorMessage: String?
    let isSaving: Bool
    let loader: PhotoLoader
    let actions: Actions

    /// What the sheet asks home to do.
    struct Actions {
        let onCapture: (_ firstID: String, _ date: Date, _ dateSetByHand: Bool) -> Void
        let onSave: (_ date: Date, _ note: String, _ photos: PhotoDrafts) -> Void
        /// Delete, confirmed, in a moment opened to edit.
        let onDelete: () -> Void
        /// Undo, in a new moment's sheet.
        let onUndo: () -> Void
        let onUndoExpired: (_ id: Int) -> Void
        let onClose: () -> Void
        let readTakenDate: PhotoTakenDateReader
    }

    var body: some View {
        NavigationStack {
            switch capture.step {
            case .choose(let choice):
                MomentChoiceStep(
                    title: capture.title,
                    choice: choice,
                    errorMessage: errorMessage,
                    isSaving: isSaving,
                    onCapture: actions.onCapture,
                    onClose: actions.onClose
                )
            case .details(let details):
                MomentDetailsStep(
                    details: details,
                    errorMessage: errorMessage,
                    isSaving: isSaving,
                    loader: loader,
                    actions: MomentDetailsStep.Actions(
                        onSave: actions.onSave,
                        onDelete: actions.onDelete,
                        onClose: actions.onClose,
                        readTakenDate: actions.readTakenDate,
                        undo: MomentDetailsStep.Undo(onUndo: actions.onUndo, onExpired: actions.onUndoExpired)
                    )
                )
                // A moment's own fields, never another's.
                .id(details.momentID)
            }
        }
    }
}

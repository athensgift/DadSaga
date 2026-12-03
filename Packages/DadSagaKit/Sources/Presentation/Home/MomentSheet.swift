import DesignSystem
import SwiftUI

/// A legendary moment's sheet (ADR-0104): the grid of firsts, and a tapped first's page pushed onto it, which records
/// the first only on Save; or a recorded first's page alone. One sheet, so going to a page and back never closes it.
struct MomentSheet: View {
    let capture: MomentCapture
    let errorMessage: String?
    let isSaving: Bool
    let loader: PhotoLoader
    let actions: Actions
    /// The page last shown, so it stays drawn while it slides back to the grid after the capture has let it go.
    @State private var lastPage: MomentDetails?

    /// What the sheet asks home to do.
    struct Actions {
        let onPick: (_ firstID: String) -> Void
        /// Back from a new first's page to the grid.
        let onBack: () -> Void
        let onSave: (_ date: Date, _ note: String, _ photos: PhotoDrafts) -> Void
        /// Delete, confirmed, in a moment opened to edit.
        let onDelete: () -> Void
        let onClose: () -> Void
        let readTakenDate: PhotoTakenDateReader
    }

    var body: some View {
        NavigationStack {
            if let firsts = capture.firsts {
                MomentChoiceStep(title: capture.title, options: firsts, onPick: actions.onPick, onClose: actions.onClose)
                    .navigationDestination(isPresented: isPageShown) {
                        if let page = capture.page ?? lastPage { pageView(page, exit: .back(title: capture.title)) }
                    }
                    .onChange(of: capture.page, initial: true) { _, page in
                        if let page { lastPage = page }
                    }
            } else if let page = capture.page {
                pageView(page, exit: .close)
            }
        }
    }

    /// The system's back button and its swipe set this to `false`.
    private var isPageShown: Binding<Bool> {
        Binding { capture.page != nil } set: { shown in
            if !shown { actions.onBack() }
        }
    }

    private func pageView(_ page: MomentDetails, exit: MomentDetailsStep.Exit) -> some View {
        MomentDetailsStep(
            details: page,
            exit: exit,
            errorMessage: errorMessage,
            isSaving: isSaving,
            loader: loader,
            actions: MomentDetailsStep.Actions(
                onSave: actions.onSave,
                onDelete: actions.onDelete,
                onLeave: exit == .close ? actions.onClose : actions.onBack,
                readTakenDate: actions.readTakenDate
            )
        )
        // A first's own fields, never another's.
        .id(page.id)
    }
}

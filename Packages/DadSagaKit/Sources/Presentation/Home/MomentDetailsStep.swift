import DesignSystem
import SwiftUI

/// Step 2: the moment's own page, for photos, a few words and the date (ADR-0042 §5). Just recorded, it offers
/// "Saved · Undo" here, since home is behind the sheet, and home celebrates once it closes; opened to edit, it offers
/// Delete instead.
/// On an iPhone Duo half-open like a laptop its heading, and its cover once it has one, stand above the fold, and
/// what the dad fills in lies below it (ADR-0043).
/// Closing never loses the moment: only what was changed and not saved, and only after asking.
struct MomentDetailsStep: View {
    let details: MomentDetails
    let errorMessage: String?
    let isSaving: Bool
    let loader: PhotoLoader
    let actions: Actions

    /// What the page asks its presenter to do.
    struct Actions {
        let onSave: (_ date: Date, _ note: String, _ photos: PhotoDrafts) -> Void
        /// Delete, confirmed, in a moment opened to edit.
        let onDelete: () -> Void
        let onClose: () -> Void
        /// Reads when a picked photo was taken, for the date (ADR-0101).
        let readTakenDate: PhotoTakenDateReader
        /// "Saved · Undo", for a moment just recorded; `nil` where the page only edits.
        var undo: Undo?
    }

    struct Undo {
        let onUndo: () -> Void
        let onExpired: (_ id: Int) -> Void
    }

    /// The date, which the photos picked here may set until the dad sets it himself (ADR-0101).
    @State private var dateDraft: EntryDateDraft
    @State private var note: String
    @State private var photos: PhotoDrafts
    @State private var isConfirmingDiscard = false
    @State private var isConfirmingDelete = false
    /// The cover full screen, opened from above the fold.
    @State private var coverViewer: PhotoViewerContent?

    /// The cover's height above the fold, where it shares the pane with the heading.
    private static let coverHeight: CGFloat = 200

    init(
        details: MomentDetails,
        errorMessage: String?,
        isSaving: Bool,
        loader: @escaping PhotoLoader,
        actions: Actions
    ) {
        self.details = details
        self.errorMessage = errorMessage
        self.isSaving = isSaving
        self.loader = loader
        self.actions = actions
        _dateDraft = State(initialValue: EntryDateDraft(
            opened: details.date,
            range: details.earliestDate...details.latestDate,
            photosMayDate: details.photosMayDate
        ))
        _note = State(initialValue: details.note)
        _photos = State(initialValue: PhotoDrafts(storedIDs: details.photoIDs))
    }

    private var date: Date { dateDraft.date(with: photos) }

    /// The date row's binding: whatever it writes, the dad chose.
    private var handSetDate: Binding<Date> {
        Binding {
            date
        } set: { picked in
            dateDraft.setByHand(picked)
        }
    }

    /// Photos, words or the date changed and not saved yet, or photos still arriving from the library.
    private var hasUnsavedChanges: Bool {
        photos != PhotoDrafts(storedIDs: details.photoIDs) || note != details.note || date != details.date
    }

    var body: some View {
        // Split, the moment's heading and its cover stand above the fold; everything to fill in lies below it.
        ReadAndActPanes(alignment: .leading, flatTitle: .inline, column: MomentColumn()) { isSplit in
            header
            if isSplit, let cover = photos.items.first {
                JournalCover(source: cover.source, loader: loader) {
                    coverViewer = details.labels.journal.photo.viewer.content(
                        entry: details.title, photos: photos.items.map(\.source), startingAt: 0
                    )
                }
                .frame(height: Self.coverHeight)
            }
        } acting: { isSplit in
            JournalPhotosField(
                photos: $photos,
                entry: details.title,
                labels: details.labels.journal.photo,
                loader: loader,
                showsCover: !isSplit,
                readTakenDate: details.photosMayDate ? actions.readTakenDate : nil
            )
            JournalNoteField(
                placeholder: details.notePlaceholder,
                hideKeyboardTitle: details.labels.journal.hideKeyboard,
                note: $note
            )
            DateRow(
                label: details.dateLabel,
                date: handSetDate,
                range: details.earliestDate...details.latestDate,
                caption: dateDraft.isFromPhoto(photos) ? details.dateFromPhoto : nil
            )
                .font(DSFont.body)
                .foregroundStyle(DSColor.textPrimary)
                .padding(.horizontal, DSSpacing.m)
                // Room above and below a caption that wraps; a single line stays inside the minimum height.
                .padding(.vertical, DSSpacing.s)
                .frame(minHeight: 50)
                .background(DSColor.surface, in: RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous))
            SheetError(message: errorMessage)
            buttons
        }
        .photoViewer($coverViewer, loader: loader)
        .onChange(of: dateDraft.isFromPhoto(photos) ? date : nil) { _, photoDate in
            // The date changed out of sight, below the photos: VoiceOver hears it, and where it came from.
            guard let photoDate else { return }
            let day = photoDate.formatted(date: .long, time: .omitted)
            AccessibilityNotification.Announcement("\(details.dateFromPhoto): \(day)").post()
        }
        .background(DSColor.background)
        .safeAreaInset(edge: .bottom) { undoBar }
        .motion(.spring(response: 0.35, dampingFraction: 0.8), value: details.undoOffer)
        .navigationTitle(details.title)
        .toolbarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button(role: .close) {
                    if hasUnsavedChanges { isConfirmingDiscard = true } else { actions.onClose() }
                }
                // A save under way can't be discarded: it writes everything anyway.
                .disabled(isSaving)
            }
        }
        .modifier(UnsavedChangesGuard(
            hasUnsavedChanges: hasUnsavedChanges,
            isAsking: $isConfirmingDiscard,
            labels: details.labels.journal,
            canSave: !isSaving && !photos.isLoading,
            isSaving: isSaving,
            onSave: { actions.onSave(date, note, photos) },
            onDiscard: actions.onClose
        ))
        .confirmationDialog(details.labels.deletion.title, isPresented: $isConfirmingDelete, titleVisibility: .visible) {
            Button(details.labels.deletion.confirmTitle, role: .destructive, action: actions.onDelete)
            Button(details.labels.deletion.cancelTitle, role: .cancel) {}
        } message: {
            Text(details.labels.deletion.message)
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: DSSpacing.xs) {
            if let heading = details.heading {
                Text(heading)
                    .font(DSFont.title)
                    .foregroundStyle(DSColor.textPrimary)
                    .accessibilityAddTraits(.isHeader)
            }
            if let line = details.line {
                Text(line)
                    .font(DSFont.subheadline)
                    .foregroundStyle(DSColor.textSecondary)
            }
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private var buttons: some View {
        VStack(spacing: DSSpacing.s) {
            // Saving several photos takes a moment: the button waits, and says so.
            PrimaryButton(details.saveTitle) { actions.onSave(date, note, photos) }
                .disabled(isSaving || photos.isLoading)
                .overlay(alignment: .trailing) {
                    if isSaving { ProgressView().padding(.trailing, DSSpacing.m) }
                }
            if !details.isNew {
                Button(details.labels.delete, systemImage: "trash", role: .destructive) { isConfirmingDelete = true }
                    .padding(.top, DSSpacing.s)
            } else if !hasUnsavedChanges {
                Button(details.notNowTitle, action: actions.onClose)
                    .font(DSFont.headline)
                    .padding(.vertical, DSSpacing.s)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.top, DSSpacing.s)
    }

    @ViewBuilder private var undoBar: some View {
        if let offer = details.undoOffer, let undo = actions.undo {
            UndoBar(offer: offer, onUndo: undo.onUndo) {
                undo.onExpired(offer.id)
            }
            // While Save runs, an Undo would be refused: it waits instead of being lost.
            .disabled(isSaving)
            .transition(.move(edge: .bottom).combined(with: .opacity))
        }
    }
}

/// The details page's column.
private struct MomentColumn: ViewModifier {
    func body(content: Content) -> some View {
        content
            .frame(maxWidth: readableWidth)
            .padding(DSSpacing.m)
            .frame(maxWidth: .infinity)
    }
}

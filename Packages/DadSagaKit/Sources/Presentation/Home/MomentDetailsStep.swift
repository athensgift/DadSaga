import DesignSystem
import SwiftUI

/// A first's own page, for photos, a few words and the date, saved together (ADR-0104 §2). A new first is recorded by
/// its Save; a recorded one is changed by it, and can be deleted.
/// On an iPhone Duo half-open like a laptop its cover, once it has one, stands above the fold, and what the dad fills
/// in lies below it (ADR-0043).
/// Leaving never loses what he changed without asking (ADR-0050).
struct MomentDetailsStep: View {
    /// How the page is left.
    enum Exit: Equatable {
        /// The sheet's only page: Close closes the sheet.
        case close
        /// Pushed from the grid: back to it, by a button named after the child while something would be lost.
        case back(title: String)
    }

    let details: MomentDetails
    let exit: Exit
    let errorMessage: String?
    let isSaving: Bool
    let loader: PhotoLoader
    let actions: Actions

    /// What the page asks its presenter to do.
    struct Actions {
        let onSave: (_ date: Date, _ note: String, _ photos: PhotoDrafts) -> Void
        /// Delete, confirmed, in a moment opened to edit.
        let onDelete: () -> Void
        /// Closes the sheet, or goes back to the grid (`Exit`).
        let onLeave: () -> Void
        /// Reads when a picked photo was taken, for the date (ADR-0101).
        let readTakenDate: PhotoTakenDateReader
    }

    /// The date, which the photos picked here may set until the dad sets it himself (ADR-0101).
    @State private var dateDraft: EntryDateDraft
    @State private var note: String
    @State private var photos: PhotoDrafts
    @State private var isConfirmingDiscard = false
    @State private var isConfirmingDelete = false
    /// The cover full screen, opened from above the fold.
    @State private var coverViewer: PhotoViewerContent?

    /// The cover's height above the fold.
    private static let coverHeight: CGFloat = 200

    init(
        details: MomentDetails,
        exit: Exit,
        errorMessage: String?,
        isSaving: Bool,
        loader: @escaping PhotoLoader,
        actions: Actions
    ) {
        self.details = details
        self.exit = exit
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
        // Split only with a cover to stand above the fold; everything to fill in lies below it (ADR-0104 §2).
        ReadAndActPanes(
            alignment: .leading, splits: !photos.items.isEmpty, flatTitle: .inline, column: MomentColumn()
        ) { isSplit in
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
                // Room above and below a caption that wraps.
                .padding(.vertical, DSSpacing.s)
                .frame(minHeight: 50)
                .background(DSColor.surface, in: RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous))
            SheetError(message: errorMessage)
            buttons
        }
        .photoViewer($coverViewer, loader: loader)
        // By the day: a photo taken earlier on the same day is no news.
        .onChange(of: dateDraft.isFromPhoto(photos) ? Calendar.current.startOfDay(for: date) : nil) { _, photoDay in
            // The date changed out of sight, below the photos: VoiceOver hears it, and where it came from.
            guard photoDay != nil else { return }
            AccessibilityNotification.Announcement(details.labels.dateFromPhoto(on: date)).post()
        }
        .background(DSColor.background)
        .navigationTitle(details.title)
        .toolbarTitleDisplayMode(.inline)
        // With nothing to lose, the system's back button and its swipe go back to the grid. Once there is, our own
        // button takes their place and asks first, as "My family" does (ADR-0050).
        .navigationBarBackButtonHidden(exit != .close && (hasUnsavedChanges || isSaving))
        .toolbar { leaveButton }
        .modifier(UnsavedChangesGuard(
            hasUnsavedChanges: hasUnsavedChanges,
            isAsking: $isConfirmingDiscard,
            labels: details.labels.journal,
            canSave: !isSaving && !photos.isLoading,
            isSaving: isSaving,
            // Saving a new first records it, with its XP: only the page's own Save does that (ADR-0006, ADR-0050 §2).
            onSave: details.momentID == nil ? nil : { actions.onSave(date, note, photos) },
            onDiscard: actions.onLeave
        ))
        .confirmationDialog(
            deletion?.title ?? "",
            isPresented: $isConfirmingDelete,
            titleVisibility: .visible,
            presenting: deletion
        ) { deletion in
            Button(deletion.confirmTitle, role: .destructive, action: actions.onDelete)
            Button(deletion.cancelTitle, role: .cancel) {}
        } message: { deletion in
            Text(deletion.message)
        }
    }

    /// The question before a recorded first goes; `nil` for a new one.
    private var deletion: DeletionPrompt? {
        if case .recorded(_, let deletion) = details.entry { deletion } else { nil }
    }

    @ToolbarContentBuilder private var leaveButton: some ToolbarContent {
        switch exit {
        case .close:
            ToolbarItem(placement: .cancellationAction) {
                Button(role: .close) {
                    if hasUnsavedChanges { isConfirmingDiscard = true } else { actions.onLeave() }
                }
                // A save under way can't be discarded: it writes everything anyway.
                .disabled(isSaving)
            }
        case .back(let title):
            if hasUnsavedChanges || isSaving {
                ToolbarItem(placement: .cancellationAction) {
                    Button(title, systemImage: "chevron.backward") { isConfirmingDiscard = true }
                        .disabled(isSaving)
                }
            }
        }
    }

    private var buttons: some View {
        VStack(spacing: DSSpacing.s) {
            // Saving several photos takes a moment: the button waits, and says so.
            PrimaryButton(details.saveTitle) { actions.onSave(date, note, photos) }
                .disabled(isSaving || photos.isLoading)
                .overlay(alignment: .trailing) {
                    if isSaving { ProgressView().padding(.trailing, DSSpacing.m) }
                }
            if deletion != nil {
                Button(details.labels.delete, systemImage: "trash", role: .destructive) { isConfirmingDelete = true }
                    .padding(.top, DSSpacing.s)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.top, DSSpacing.s)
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

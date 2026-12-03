import Application
import Domain
import Foundation

/// Legendary moments (ADR-0104): the grid of firsts, and a first's page, which records it only on Save. A recorded
/// first opens straight at its page.
extension HomeViewModel {
    /// Opens the grid for the child home shows.
    public func startCapture() {
        guard let overview else { return }
        errorMessage = nil
        momentCapture = momentsFormatter.capture(
            for: overview.child,
            age: overview.adventure.age,
            catalog: overview.catalog,
            moments: overview.moments
        )
    }

    /// A first tapped on the grid: its page, dated now. Nothing is recorded until its Save.
    public func pickFirst(id: String) {
        // A second tap before the page covers the grid would date it anew, and an untouched page would look changed.
        guard let capture = momentCapture, capture.page == nil, capture.firsts?.contains(where: { $0.id == id }) == true,
              let overview,
              let child = overview.profile.children.first(where: { $0.id == capture.childID }),
              let first = overview.catalog.first(id: id) else { return }
        errorMessage = nil
        momentCapture?.page = momentsFormatter.newPage(first, for: child, now: now())
    }

    /// Back from a new first's page to the grid, which holds nothing to lose.
    public func backToFirsts() {
        guard momentCapture?.firsts != nil, !isCompleting else { return }
        errorMessage = nil
        momentCapture?.page = nil
    }

    /// Opens a captured moment's page, to change its date, note or photos, or to delete it. No celebration.
    public func editMoment(id: UUID) {
        editMoment(id: id, in: overview)
    }

    /// - Parameter overview: what to find the moment in, e.g. what a link's own load read.
    func editMoment(id: UUID, in overview: HomeOverview?) {
        guard let overview,
              let moment = overview.moments.moments(for: overview.child.id).first(where: { $0.eventID == id }) else { return }
        errorMessage = nil
        momentCapture = MomentCapture(
            id: UUID(),
            childID: overview.child.id,
            title: overview.child.name,
            firsts: nil,
            page: momentsFormatter.details(moment, for: overview.child, now: now())
        )
    }

    /// The page's Save. A new first is recorded with its date, note and photos in one write, with its XP; the sheet
    /// closes, home celebrates and its bar offers the Undo, as for a quest (ADR-0104 §3, §4). A recorded one is changed
    /// and the sheet closes. On failure the page stays, with an error.
    public func saveMoment(date: Date, note: String, photos: PhotoDrafts) async {
        guard let capture = momentCapture, let page = capture.page else { return }
        switch page.entry {
        case .recorded(let momentID, _):
            await perform {
                try await self.useCases.moments.update.execute(
                    momentID: momentID,
                    happenedOn: date,
                    note: note,
                    photos: photos.entryPhotos,
                    now: self.now()
                )
            }
        case .new(let firstID):
            let request = CaptureMomentRequest(
                firstID: firstID,
                childID: capture.childID,
                date: date,
                journal: JournalInput(note: note, photos: photos.pickedPhotos)
            )
            let visit = departures
            guard let change = await record({
                try await self.useCases.moments.capture.execute(request, now: self.now())
            }) else { return }
            momentCapture = nil
            celebrate(change, skill: nil, moment: page.title, begunOn: visit)
        }
    }

    /// Delete, confirmed, in a moment opened to edit: the moment goes with its photos and the sheet closes. His title
    /// stays (ADR-0055 §3).
    public func deleteMoment() async {
        guard let momentID = momentCapture?.page?.momentID else { return }
        await perform(orSay: strings.text("Couldn't delete. Please try again.")) {
            // A deletion keeps the title he holds now, the last card's included: the bar's Undo could no longer
            // take that card back whole, so its offer ends.
            self.undoOffer = nil
            try await self.useCases.deleteEvent.execute(eventID: momentID)
        }
    }

    /// When a photo just picked says it was taken, for its moment's date (ADR-0101).
    public func photoTakenDate(of imageData: Data) async -> Date? {
        await useCases.moments.getTakenDate.execute(imageData: imageData)
    }

    /// Image data for a stored photo, or `nil` if it is gone.
    public func photoData(id: String, maxPixelSize: Int) async -> Data? {
        await useCases.moments.getPhoto.execute(id: id, maxPixelSize: maxPixelSize)
    }

    /// Runs a change to the open moment that earns nothing: closes its sheet and refreshes, or shows an error and keeps
    /// it open. A link from outside waits while it runs (`receive`), so the sheet is still the moment's.
    /// - Parameter failure: what the sheet says if it fails; "Couldn't save" unless given.
    func perform(orSay failure: String? = nil, _ action: () async throws -> Void) async {
        guard !isCompleting else { return }
        isCompleting = true
        defer { isCompleting = false }
        errorMessage = nil
        do {
            try await action()
            momentCapture = nil
            await load()
        } catch {
            errorMessage = failure ?? saveFailedMessage
        }
    }
}

import Domain
import Foundation

/// What recording something did to the dad's progress.
public struct ProgressChange: Hashable, Sendable {
    public let before: DadProgress
    public let after: DadProgress
    /// The event that was recorded, so the dad can undo it. `nil` when nothing was recorded.
    public let eventID: UUID?

    public init(before: DadProgress, after: DadProgress, eventID: UUID?) {
        self.before = before
        self.after = after
        self.eventID = eventID
    }
}

public enum ProgressError: Error, Equatable {
    case unknownQuest(String)
    case unknownBoss(String)
    case unknownEvent
    /// More than `ProgressEvent.photoLimit` photos on one entry.
    case tooManyPhotos
    /// An edit kept a photo the entry doesn't have.
    case unknownPhoto
    /// Recording before onboarding: there is no player to be the entry's author.
    case noProfile
    /// Changing an entry another parent recorded: each parent edits, undoes and deletes only their own (ADR-0065 §3.4).
    case notYourEntry
    /// Dating a quest or a boss after today (by the day: a later hour of today is fine).
    case dateInFuture
    /// Dating a quest or a boss of after the birth before the child's birth day (ADR-0053 §3).
    case dateBeforeBirth
}

/// The days a quest or a boss can be dated, the rule of a first's too (`UnlockRules.canDate`): never after today, and
/// from the birth day, unless its card is of a world before the birth. A child who isn't in the family has no birth
/// day to ask.
struct EntryDating {
    let timeZone: TimeZone
    let now: Date
    /// The day it is dated now, when this edits an entry: that day stays allowed, so correcting a note never has to
    /// move it.
    var current: Date?

    func check(
        _ date: Date, kind: ProgressEvent.Kind, childID: UUID, player: PlayerProfile, catalog: ContentCatalog
    ) throws {
        let day = CalendarDay(date, in: timeZone), today = CalendarDay(now, in: timeZone)
        guard day <= today else { throw ProgressError.dateInFuture }
        guard let worldID = worldID(of: kind, in: catalog),
              let child = player.children.first(where: { $0.id == childID }) else { return }
        let allowed = UnlockRules.canDate(
            beforeBirth: catalog.world(id: worldID)?.isBeforeBirth == true, on: day, child: child, today: today,
            current: current.map { CalendarDay($0, in: timeZone) }
        )
        guard allowed else { throw ProgressError.dateBeforeBirth }
    }

    private func worldID(of kind: ProgressEvent.Kind, in catalog: ContentCatalog) -> String? {
        switch kind {
        case .quest(let id): catalog.quest(id: id)?.worldID
        case .boss(let id): catalog.boss(id: id)?.worldID
        case .first: nil
        }
    }
}

/// The one way a quest, a boss or a first is recorded: check the content exists, store the event with the dad's note
/// and photos, and say what it changed. A boss counts once per child for each parent, a first once per child for the
/// family (ADR-0065 §3.3): when he already beat the boss with the child, or anyone already captured the first, nothing
/// is stored and the change has no `eventID`. Nothing is kept for the title, so an Undo can take it back (ADR-0055 §3).
/// The entry's author is the stored player (ADR-0065 §5).
struct ProgressRecorder {
    let contentRepository: any ContentRepository
    let progressRepository: any ProgressRepository
    let profileRepository: any ProfileRepository
    let photoStore: any PhotoStore

    /// - Parameters:
    ///   - unknown: thrown when the catalog has no such content.
    ///   - check: a rule of this kind of entry, asked with the content's current id before anything is read or
    ///     written for it; what it throws is passed on.
    func record(
        _ kind: ProgressEvent.Kind,
        childID: UUID,
        date: Date,
        journal: JournalInput,
        unknown: some Error,
        check: (PlayerProfile, ContentCatalog, ProgressEvent.Kind) throws -> Void = { _, _, _ in }
    ) async throws -> ProgressChange {
        guard let player = try await profileRepository.fetchProfile() else { throw ProgressError.noProfile }
        let catalog = try await contentRepository.fetchCatalog()
        // Stored under the content's current id, even when asked by a former one (e.g. an old widget link).
        guard let kind = catalog.canonical(kind) else { throw unknown }
        try check(player, catalog, kind)
        let events = try await progressRepository.fetchEvents()
        let before = DadProgress(of: player, events: events, catalog: catalog)
        let unchanged = ProgressChange(before: before, after: before, eventID: nil)
        // The usual repeat stops here, before any photo is written; `record` still catches two saves at once.
        let isRecorded = switch kind {
        case .quest: false
        case .boss(let id): before.defeatedBossIDs(for: childID).contains(id)
        case .first(let id): FamilyMoments(events: events, catalog: catalog).capturedFirstIDs(for: childID).contains(id)
        }
        guard !isRecorded else { return unchanged }
        let recorder = EventRecorder(progressRepository: progressRepository, photoStore: photoStore)
        guard let event = try await recorder.record(
            kind, authorID: player.id, childID: childID, date: date, journal: journal
        ) else {
            return unchanged
        }
        return ProgressChange(
            before: before, after: DadProgress(of: player, events: events + [event], catalog: catalog), eventID: event.id
        )
    }
}

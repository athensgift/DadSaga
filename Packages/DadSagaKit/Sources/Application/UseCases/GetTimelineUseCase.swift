import Domain
import Foundation

/// What the timeline screen shows, from one read of the saga (ADR-0028 §1): the family's children, in the profile's
/// order, for the filters, and everything they have done, newest first.
public struct FamilyTimeline: Hashable, Sendable {
    public let children: [Child]
    public let entries: [TimelineEntry]
    /// The worlds of before the birth: a card of one can be dated any day, the others from the birth day, when the dad
    /// changes the date of an entry (`UnlockRules.canDate`).
    public let beforeBirthWorldIDs: Set<String>

    public init(children: [Child], entries: [TimelineEntry], beforeBirthWorldIDs: Set<String>) {
        self.children = children
        self.entries = entries
        self.beforeBirthWorldIDs = beforeBirthWorldIDs
    }
}

/// The family's children and everything they have done.
public protocol GetTimelineUseCase: Sendable {
    func execute() async throws -> FamilyTimeline
}

/// Only the family's entries: a child removed from the family (ADR-0065 §4), or with no row, leaves the timeline with
/// their entries, which still count for their author. No saga, no children and no entries.
public struct DefaultGetTimelineUseCase: GetTimelineUseCase {
    private let contentRepository: any ContentRepository
    private let wholeSaga: any WholeSagaRepository

    public init(contentRepository: any ContentRepository, wholeSaga: any WholeSagaRepository) {
        self.contentRepository = contentRepository
        self.wholeSaga = wholeSaga
    }

    public func execute() async throws -> FamilyTimeline {
        async let saga = wholeSaga.readAll()
        let catalog = try await contentRepository.fetchCatalog()
        // What the read left out of a newer DadSaga's data is not said here: only a copy asks to update (ADR-0065 §1).
        guard let saga = try await saga?.saga else { return FamilyTimeline(children: [], entries: [], beforeBirthWorldIDs: []) }
        let children = saga.profile.children
        let family = Set(children.map(\.id))
        let entries = Timeline.entries(from: saga.events, catalog: catalog).filter { family.contains($0.childID) }
        return FamilyTimeline(
            children: children, entries: entries, beforeBirthWorldIDs: Set(catalog.worlds.filter(\.isBeforeBirth).map(\.id))
        )
    }
}

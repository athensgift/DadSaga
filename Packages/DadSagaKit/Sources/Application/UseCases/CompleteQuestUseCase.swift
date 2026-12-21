import Domain
import Foundation

/// Records that the dad did a quest in real life, with one of his children, and anything he wrote or photographed.
/// Quests are repeatable and always give their XP.
/// `date` is the day it happened: any day up to `now`, from the child's birth day for a card after the birth
/// (`EntryDating`).
public protocol CompleteQuestUseCase: Sendable {
    func execute(
        questID: String, childID: UUID, on date: Date, journal: JournalInput, now: Date
    ) async throws -> ProgressChange
}

extension CompleteQuestUseCase {
    /// For a caller with no clock of its own: now is now.
    public func execute(
        questID: String, childID: UUID, on date: Date, journal: JournalInput
    ) async throws -> ProgressChange {
        try await execute(questID: questID, childID: childID, on: date, journal: journal, now: .now)
    }
}

public struct DefaultCompleteQuestUseCase: CompleteQuestUseCase {
    private let recorder: ProgressRecorder
    private let timeZone: TimeZone

    public init(
        contentRepository: any ContentRepository,
        progressRepository: any ProgressRepository,
        profileRepository: any ProfileRepository,
        photoStore: any PhotoStore,
        timeZone: TimeZone = .autoupdatingCurrent
    ) {
        self.timeZone = timeZone
        recorder = ProgressRecorder(
            contentRepository: contentRepository,
            progressRepository: progressRepository,
            profileRepository: profileRepository,
            photoStore: photoStore
        )
    }

    public func execute(
        questID: String, childID: UUID, on date: Date, journal: JournalInput, now: Date
    ) async throws -> ProgressChange {
        try await recorder.record(
            .quest(id: questID), childID: childID, date: date, journal: journal, unknown: ProgressError.unknownQuest(questID)
        ) { player, catalog, kind in
            try EntryDating(timeZone: timeZone, now: now)
                .check(date, kind: kind, childID: childID, player: player, catalog: catalog)
        }
    }
}

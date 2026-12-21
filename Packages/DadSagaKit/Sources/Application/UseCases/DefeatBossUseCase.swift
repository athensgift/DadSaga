import Domain
import Foundation

/// Records that the dad got through a boss fight in real life with one of his children. Each boss gives its badge and
/// XP once per child; confirming an already defeated boss changes nothing.
/// `date` is the day it happened: any day up to `now`, from the child's birth day for a card after the birth
/// (`EntryDating`).
public protocol DefeatBossUseCase: Sendable {
    func execute(
        bossID: String, childID: UUID, on date: Date, journal: JournalInput, now: Date
    ) async throws -> ProgressChange
}

extension DefeatBossUseCase {
    /// For a caller with no clock of its own: now is now.
    public func execute(
        bossID: String, childID: UUID, on date: Date, journal: JournalInput
    ) async throws -> ProgressChange {
        try await execute(bossID: bossID, childID: childID, on: date, journal: journal, now: .now)
    }
}

public struct DefaultDefeatBossUseCase: DefeatBossUseCase {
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
        bossID: String, childID: UUID, on date: Date, journal: JournalInput, now: Date
    ) async throws -> ProgressChange {
        try await recorder.record(
            .boss(id: bossID), childID: childID, date: date, journal: journal, unknown: ProgressError.unknownBoss(bossID)
        ) { player, catalog, kind in
            try EntryDating(timeZone: timeZone, now: now)
                .check(date, kind: kind, childID: childID, player: player, catalog: catalog)
        }
    }
}

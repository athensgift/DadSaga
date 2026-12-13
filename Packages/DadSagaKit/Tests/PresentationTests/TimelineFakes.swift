import Application
import Domain
import Foundation

@MainActor
final class TimelineLogs {
    private var current: FakeTimelineLog?

    /// The first call makes the log; later calls share it.
    func log(for events: [ProgressEvent], children: [Child]) -> FakeTimelineLog {
        if let current { return current }
        let log = FakeTimelineLog(events: events, children: children)
        current = log
        return log
    }
}

actor FakeTimelineLog: GetTimelineUseCase, DeleteEventUseCase, UpdateJournalUseCase, UpdateMomentUseCase {
    private var events: [ProgressEvent]
    private var children: [Child]
    /// Every change throws from now on.
    private var isFailing = false
    /// Every read throws while it is set.
    private var isFailingReads = false
    /// The `now` the last moment update was given.
    private(set) var lastMomentNow: Date?

    func failFromNowOn() {
        isFailing = true
    }

    func failReadsFromNowOn() {
        isFailingReads = true
    }

    func readAgain() {
        isFailingReads = false
    }

    /// The family changes, as when a child is removed on another tab.
    func setChildren(_ children: [Child]) {
        self.children = children
    }

    init(events: [ProgressEvent], children: [Child]) {
        self.events = events
        self.children = children
    }

    func execute() async throws -> FamilyTimeline {
        if isFailingReads { throw StubError.boom }
        return FamilyTimeline(children: children, entries: Timeline.entries(from: events, catalog: HeroStub.catalog))
    }

    func execute(eventID: UUID) async throws {
        if isFailing { throw MomentError.unknownMoment }
        events.removeAll { $0.id == eventID }
    }

    func execute(eventID: UUID, note: String?, photos: [EntryPhoto]) async throws {
        if isFailing { throw MomentError.unknownMoment }
        guard let index = events.firstIndex(where: { $0.id == eventID }) else { return }
        let old = events[index]
        let photoIDs = photos.enumerated().map { index, photo in
            switch photo {
            case .kept(let id): id
            case .added: "new-photo-\(index)"
            }
        }
        events[index] = ProgressEvent(
            id: old.id, kind: old.kind, childID: old.childID, date: old.date, note: note, photoIDs: photoIDs
        )
    }

    func execute(momentID: UUID, happenedOn date: Date, note: String?, photos: [EntryPhoto], now: Date) async throws {
        guard let index = events.firstIndex(where: { $0.id == momentID }) else { return }
        lastMomentNow = now
        try await execute(eventID: momentID, note: note, photos: photos)
        let old = events[index]
        events[index] = ProgressEvent(
            id: old.id, kind: old.kind, childID: old.childID, date: date, note: old.note, photoIDs: old.photoIDs
        )
    }
}

struct StubTakenDate: GetPhotoTakenDateUseCase {
    var date: Date?

    func execute(imageData: Data) async -> Date? {
        date
    }
}

struct StubGetPhoto: GetPhotoUseCase {
    func execute(id: String, maxPixelSize: Int) async -> Data? {
        nil
    }
}

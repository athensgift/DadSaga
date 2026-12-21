import Application
import Domain
import Foundation
import Testing

/// The day a quest or a boss is dated, when it is recorded and when the dad moves it from the timeline: the rule of a
/// first's date (`UnlockRules.canDate`), so the three kinds of card on the timeline are dated alike.
@Suite("A date on every card")
struct EntryDatingTests {
    static let utc = TimeZone(identifier: "UTC") ?? .gmt
    /// 12 January 1970, 13:46 UTC.
    let now = Date(timeIntervalSince1970: 1_000_000)
    /// Born on 1 October 1969.
    static let lena = Child(name: "Λένα", birthDay: CalendarDay(year: 1969, month: 10, day: 1))
    let dad = TheDad(children: [lena])
    let content = StubContentRepository(result: .success(ContentCatalog(
        worlds: [
            World(id: "w0", order: 0, title: Stub.text, tagline: Stub.text, span: .beforeBirth),
            World(id: "w1", order: 1, title: Stub.text, tagline: Stub.text, span: .months(min: 0, max: 8))
        ],
        quests: [
            Quest(id: "q0", worldID: "w0", title: Stub.text, description: Stub.text, skill: .care, xp: 20, minAgeMonths: 0),
            Quest(id: "q1", worldID: "w1", title: Stub.text, description: Stub.text, skill: .care, xp: 20, minAgeMonths: 0)
        ],
        bosses: [
            BossFight(id: "b1", worldID: "w1", title: Stub.text, intro: Stub.text, guide: [], badge: Stub.text,
                      skill: .care, xp: 100, minAgeMonths: 0)
        ],
        firsts: []
    )))
    let repository = SpyProgressRepository()
    let photos = SpyPhotoStore()
    let child = lena.id

    var completeQuest: DefaultCompleteQuestUseCase {
        DefaultCompleteQuestUseCase(
            contentRepository: content, progressRepository: repository, profileRepository: dad, photoStore: photos,
            timeZone: Self.utc
        )
    }

    var defeatBoss: DefaultDefeatBossUseCase {
        DefaultDefeatBossUseCase(
            contentRepository: content, progressRepository: repository, profileRepository: dad, photoStore: photos,
            timeZone: Self.utc
        )
    }

    var updateJournal: DefaultUpdateJournalUseCase {
        DefaultUpdateJournalUseCase(
            contentRepository: content, profileRepository: dad, progressRepository: repository, photoStore: photos,
            timeZone: Self.utc
        )
    }

    private func day(_ days: Double) -> Date { now.addingTimeInterval(days * 86_400) }
    private let before = Date(timeIntervalSince1970: -200 * 86_400)
    private var noJournal: JournalInput { JournalInput(note: nil, photos: []) }

    @Test("Given a day last week, when completing a quest, then it is stored on that day")
    func questOnAnEarlierDay() async throws {
        _ = try await completeQuest.execute(questID: "q1", childID: child, on: day(-7), journal: noJournal, now: now)

        #expect(try await repository.fetchEvents().first?.date == day(-7))
    }

    @Test("Given a day tomorrow, when completing a quest or a boss, then it is refused and nothing is stored")
    func futureIsRefused() async throws {
        await #expect(throws: ProgressError.dateInFuture) {
            try await completeQuest.execute(questID: "q1", childID: child, on: day(1), journal: noJournal, now: now)
        }
        await #expect(throws: ProgressError.dateInFuture) {
            try await defeatBoss.execute(bossID: "b1", childID: child, on: day(1), journal: noJournal, now: now)
        }

        #expect(try await repository.fetchEvents().isEmpty)
    }

    @Test("Given a later hour of today, when completing a quest, then it is today's: the day counts, not the hour")
    func laterTodayIsToday() async throws {
        _ = try await completeQuest.execute(
            questID: "q1", childID: child, on: now.addingTimeInterval(3_600), journal: noJournal, now: now
        )

        #expect(try await repository.fetchEvents().count == 1)
    }

    @Test("Given a day before the birth, when recording a card of after it, then it is refused; of before it, any day")
    func beforeTheBirth() async throws {
        await #expect(throws: ProgressError.dateBeforeBirth) {
            try await completeQuest.execute(questID: "q1", childID: child, on: before, journal: noJournal, now: now)
        }
        await #expect(throws: ProgressError.dateBeforeBirth) {
            try await defeatBoss.execute(bossID: "b1", childID: child, on: before, journal: noJournal, now: now)
        }
        #expect(try await repository.fetchEvents().isEmpty)

        _ = try await completeQuest.execute(questID: "q0", childID: child, on: before, journal: noJournal, now: now)

        #expect(try await repository.fetchEvents().first?.date == before)
    }

    @Test("Given a quest, when its day is moved, then only the date changes and the note and photos stay")
    func movingTheDate() async throws {
        _ = try await completeQuest.execute(
            questID: "q1", childID: child, on: now, journal: JournalInput(note: "a", photos: [Data([1])]), now: now
        )
        let event = try #require(try await repository.fetchEvents().first)

        try await updateJournal.execute(
            eventID: event.id, happenedOn: day(-3), note: "a", photos: [.kept(event.photoIDs[0])], now: now
        )

        let moved = try #require(try await repository.fetchEvents().first)
        #expect(moved.date == day(-3))
        #expect(moved.note == "a")
        #expect(moved.photoIDs == event.photoIDs)
        #expect(moved.kind == event.kind)
        #expect(moved.id == event.id)
    }

    @Test("Given a quest, when moving it past today or before the birth, then it is refused and stays where it was")
    func movingOutOfTheWindow() async throws {
        _ = try await completeQuest.execute(questID: "q1", childID: child, on: day(-1), journal: noJournal, now: now)
        let event = try #require(try await repository.fetchEvents().first)

        await #expect(throws: ProgressError.dateInFuture) {
            try await updateJournal.execute(eventID: event.id, happenedOn: day(1), note: nil, photos: [], now: now)
        }
        await #expect(throws: ProgressError.dateBeforeBirth) {
            try await updateJournal.execute(eventID: event.id, happenedOn: before, note: nil, photos: [], now: now)
        }

        #expect(try await repository.fetchEvents().first?.date == day(-1))
    }

    @Test("Given an entry dated before the birth by an earlier build, when its note is corrected, then it isn't moved")
    func anOldDateStaysWhenNotMoved() async throws {
        _ = try await completeQuest.execute(questID: "q0", childID: child, on: before, journal: noJournal, now: now)
        let event = try #require(try await repository.fetchEvents().first)

        // A card of before the birth, like this one, goes any day; a card of after it, dated early, only keeps its day.
        try await updateJournal.execute(eventID: event.id, happenedOn: event.date, note: "x", photos: [], now: now)

        #expect(try await repository.fetchEvents().first?.note == "x")
        #expect(try await repository.fetchEvents().first?.date == before)
    }

    @Test("Given an entry of after the birth that sits before it, when its day is kept or moved later, then both go")
    func anEntryBeforeTheBirthMayMoveLater() async throws {
        let stray = ProgressEvent(kind: .quest(id: "q1"), childID: child, date: before)
        try await repository.add(stray)

        try await updateJournal.execute(eventID: stray.id, happenedOn: stray.date, note: "x", photos: [], now: now)
        try await updateJournal.execute(eventID: stray.id, happenedOn: day(-2), note: "x", photos: [], now: now)

        #expect(try await repository.fetchEvents().first?.date == day(-2))
    }

    @Test("Given a boss, when its day is moved earlier, then it still counts once, with the same XP and badge")
    func movingABossKeepsItCountedOnce() async throws {
        let change = try await defeatBoss.execute(bossID: "b1", childID: child, on: now, journal: noJournal, now: now)
        let event = try #require(try await repository.fetchEvents().first)

        try await updateJournal.execute(eventID: event.id, happenedOn: day(-5), note: nil, photos: [], now: now)
        let again = try await defeatBoss.execute(bossID: "b1", childID: child, on: day(-1), journal: noJournal, now: now)

        let events = try await repository.fetchEvents()
        #expect(events.map(\.date) == [day(-5)])
        #expect(again.eventID == nil)
        #expect(again.after.totalXP == change.after.totalXP)
        #expect(again.after.defeatedBossIDs(for: child) == change.after.defeatedBossIDs(for: child))
    }
}

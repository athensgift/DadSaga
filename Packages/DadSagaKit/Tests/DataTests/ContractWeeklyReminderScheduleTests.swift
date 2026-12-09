import Application
import ContractCatalogSupport
import ContractDomainSupport
import ContractTestSupport
import Data
import Domain
import Foundation
import Testing

/// `contract/rules/weekly-reminder-schedule.json`, replayed by Android's suite of the same name through its use cases
/// (ADR-0110 §12). In DataTests, since the fixture catalog loads through Data. `.serialized`, as a suite that records
/// (ADR-0084 §3).
@Suite("Contract weekly reminder schedule", .serialized)
struct ContractWeeklyReminderScheduleTests {
    /// The one test that writes `contract/rules/weekly-reminder-schedule.json`.
    @Test("Given the fixture catalog, when scheduling the weekly notes, then they are what the recorded file holds")
    func recordedSchedule() async throws {
        try Contract.check(try await fixtureRecord(), at: "rules/weekly-reminder-schedule.json")
    }

    @Test("Given the record, when reading its scenarios, then each case it is there for is in it")
    func everyCase() async throws {
        let scenarios = Dictionary(uniqueKeysWithValues: try await fixtureRecord().scenarios.map { ($0.name, $0) })
        let oneChild = try #require(scenarios["oneChild"])
        #expect(oneChild.pending.count == DefaultScheduleWeeklyRemindersUseCase.weeksAhead)
        let siblings = try #require(scenarios["siblings"]).pending.map(\.childID)
        #expect(siblings.count == 4 && !siblings.contains(WeeklyReminderScheduleContract.cleo.uuidString))
        let takingTurns = [WeeklyReminderScheduleContract.ada, WeeklyReminderScheduleContract.ben].map(\.uuidString)
        #expect(Set(siblings) == Set(takingTurns))
        let arrived = try #require(scenarios["noteArrived"])
        #expect(arrived.pending.count == 3 && arrived.savedNoteTimes.count == 4)
        #expect(try #require(scenarios["questDone"]).pending.count == 3)
        #expect(try #require(scenarios["athensSpring"]).pending.contains { $0.time == "2026-03-29T04:00" })
        #expect(try #require(scenarios["athensAutumn"]).pending.contains { $0.time == "2026-10-25T03:30" })
        #expect(try #require(scenarios["lordHowe"]).pending.contains { $0.time == "2026-10-04T02:30" })
        #expect(try #require(scenarios["dueLaterToday"]).pending.first?.time == "2026-11-21T10:00")
        let gap = try #require(scenarios["savedTimeInAGap"])
        #expect(gap.pending.first?.time == "2026-03-29T10:00" && gap.savedNoteTimes.count == 4)
    }

    private func fixtureRecord() async throws -> WeeklyReminderScheduleContract {
        try await WeeklyReminderScheduleContract.recorded(on: try await ContractCatalog.load())
    }
}

/// What `DefaultScheduleWeeklyRemindersUseCase` sets, over a family stored in memory, on the fixture catalog: each
/// scenario's family, settings, note times saved by an earlier run, zone, first weekday and `now`, then the notes left
/// waiting (as wall-clock time, quest, child and body) and the note times saved. A wall-clock time is
/// `yyyy-MM-ddTHH:mm`, with no zone. The body is the quest's English title, after the child's name and " · " when there
/// are several children.
struct WeeklyReminderScheduleContract: Codable, Equatable {
    struct Reminder: Codable, Equatable {
        let isEnabled: Bool
        let weekday: Int
        let hour: Int
        let minute: Int
        let wasOffered: Bool

        init(_ reminder: WeeklyReminder) {
            isEnabled = reminder.isEnabled
            weekday = reminder.weekday
            hour = reminder.hour
            minute = reminder.minute
            wasOffered = reminder.wasOffered
        }
    }

    struct Note: Codable, Equatable {
        let time: String
        let questID: String
        let childID: String
        let body: String
    }

    struct Scenario: Codable, Equatable {
        let name: String
        let playerID: String
        let children: [ChildCase]
        let events: [EventCase]
        let reminder: Reminder
        let noteTimes: [String]
        let zone: String
        let firstWeekday: Int
        let now: String
        let pending: [Note]
        let savedNoteTimes: [String]
    }

    let scenarios: [Scenario]

    static let ada = SagaCases.id("CA000000-0000-4000-8000-0000000000A1")
    static let ben = SagaCases.id("CB000000-0000-4000-8000-0000000000B1")
    /// Past the last world.
    static let cleo = SagaCases.id("CC000000-0000-4000-8000-0000000000C1")

    static func recorded(on catalog: ContentCatalog) async throws -> WeeklyReminderScheduleContract {
        var scenarios: [Scenario] = []
        for input in try inputs(on: catalog) {
            scenarios.append(try await run(input, on: catalog))
        }
        return WeeklyReminderScheduleContract(scenarios: scenarios)
    }

    private struct Input {
        let name: String
        let children: [Child]
        let events: [ProgressEvent]
        let reminder: WeeklyReminder
        let noteTimes: [DateComponents]
        let zone: String
        let firstWeekday: Int
        let now: String
    }

    private static func run(_ input: Input, on catalog: ContentCatalog) async throws -> Scenario {
        let store = LocalStore.inMemory()
        let profile = PlayerProfile(id: SagaCases.dad, children: input.children, heroClassID: "h")
        try await store.wholeSaga.replaceAll(
            with: StoredSaga(profile: profile, events: input.events, outfit: Outfit(), kept: KeptStanding())
        )
        let calendar = try ContractValues.calendar(zone: input.zone, firstWeekday: input.firstWeekday)
        let settings = RecordedSettings(reminder: input.reminder, times: input.noteTimes)
        let scheduler = AllowedScheduler()
        let sut = DefaultScheduleWeeklyRemindersUseCase(
            settings: settings,
            scheduler: scheduler,
            profileRepository: store.profiles,
            highlights: DefaultGetWeeklyHighlightsUseCase(
                contentRepository: FixtureContent(catalog: catalog), profileRepository: store.profiles,
                progressRepository: store.progress, photoStore: NoPhotos(), calendar: calendar
            ),
            text: EnglishReminderText(),
            calendar: calendar
        )

        await sut.execute(on: try ContractValues.instant(input.now))

        return Scenario(
            name: input.name,
            playerID: SagaCases.dad.uuidString,
            children: input.children.map(ChildCase.init),
            events: try input.events.map(EventCase.init),
            reminder: Reminder(input.reminder),
            noteTimes: try input.noteTimes.map(text),
            zone: input.zone,
            firstWeekday: input.firstWeekday,
            now: input.now,
            pending: try await scheduler.pending.map { reminder in
                guard case .quest(let questID, let childID) = reminder.link else {
                    throw ContractValueError(text: "a note links to its quest")
                }
                return Note(time: try text(reminder.time), questID: questID, childID: childID.uuidString,
                            body: reminder.body)
            },
            savedNoteTimes: try await settings.noteTimes().map(text)
        )
    }

    // swiftlint:disable:next function_body_length
    private static func inputs(on catalog: ContentCatalog) throws -> [Input] {
        let afterBirth = catalog.worlds.filter { !$0.isBeforeBirth }
        guard afterBirth.count >= 2, case .months(let firstMin, _) = afterBirth[0].span,
              case .months(let secondMin, _) = afterBirth[1].span,
              let last = afterBirth.last, case .months(_, let lastMax?) = last.span
        else { throw ContractValueError(text: "two worlds after birth, the last one ending") }
        // Ada in the first world after birth, Ben in the second, Cleo past the last, on the day of `now` in `zone`.
        // swiftlint:disable:next large_tuple
        func family(_ now: String, _ zone: String) throws -> (ada: Child, ben: Child, cleo: Child) {
            let today = CalendarDay(try ContractValues.instant(now), in: try ContractValues.zone(zone))
            return (
                Child(id: ada, name: "Ada", birthDay: today.adding(months: -(firstMin + 2)), gender: .girl),
                Child(id: ben, name: "Ben", birthDay: today.adding(months: -(secondMin + 1))),
                Child(id: cleo, name: "Cleo", birthDay: today.adding(months: -(lastMax + 2)), gender: .girl)
            )
        }
        func reminder(_ weekday: Int, _ hour: Int, _ minute: Int) -> WeeklyReminder {
            WeeklyReminder(isEnabled: true, weekday: weekday, hour: hour, minute: minute, wasOffered: true)
        }
        let utc = "UTC"
        let wednesday = "2026-11-18T12:00:00Z"
        let plain = try family(wednesday, utc)

        // This week's quest done by the dad an hour ago: this Saturday's note is left out.
        let calendar = try ContractValues.calendar(zone: utc, firstWeekday: 2)
        let now = try ContractValues.instant(wednesday)
        let week = WeeklyQuest.week(containing: now, calendar: calendar)
        let profile = PlayerProfile(id: SagaCases.dad, children: [plain.ada], heroClassID: "h")
        guard let quest = WeeklyQuest.pick(
            for: plain.ada, family: FamilyFacts(profile: profile, child: plain.ada), in: catalog, week: week,
            calendar: calendar
        ) else { throw ContractValueError(text: "a quest for Ada this week") }
        let done = ProgressEvent(
            id: SagaCases.numbered(0x700), authorID: SagaCases.dad, kind: .quest(id: quest.id), childID: ada,
            date: now.addingTimeInterval(-3600)
        )

        let saturday = "2026-11-21T11:00:00Z"
        let athensSpring = "2026-03-18T12:00:00Z"
        let athensAutumn = "2026-10-21T12:00:00Z"
        let lordHowe = "2026-09-30T00:00:00Z"
        let saturdayMorning = "2026-11-21T09:00:00Z"
        // 04:15 in Athens, a quarter of an hour after the clocks jumped from 03:00 to 04:00.
        let afterTheJump = "2026-03-29T01:15:00Z"
        let athens = "Europe/Athens"
        let howe = "Australia/Lord_Howe"
        let spring = try family(athensSpring, athens)
        return [
            Input(name: "oneChild", children: [plain.ada], events: [], reminder: reminder(7, 10, 0), noteTimes: [],
                  zone: utc, firstWeekday: 2, now: wednesday),
            Input(name: "siblings", children: [plain.ada, plain.cleo, plain.ben], events: [],
                  reminder: reminder(1, 9, 30), noteTimes: [], zone: utc, firstWeekday: 1, now: wednesday),
            // This Saturday's note arrived an hour ago; the dad then moved the reminder to Sunday, in the same week.
            Input(name: "noteArrived", children: [plain.ada], events: [], reminder: reminder(1, 10, 0),
                  noteTimes: [(2026, 11, 21), (2026, 11, 28), (2026, 12, 5), (2026, 12, 12)].map {
                      DateComponents(year: $0.0, month: $0.1, day: $0.2, hour: 10, minute: 0)
                  },
                  zone: utc, firstWeekday: 2, now: saturday),
            Input(name: "questDone", children: [plain.ada], events: [done], reminder: reminder(7, 10, 0),
                  noteTimes: [], zone: utc, firstWeekday: 2, now: wednesday),
            // Sunday 03:30 on 29 March 2026 is skipped: the note is due when the clocks jump, at 04:00. Last week's
            // note time is not this week's.
            Input(name: "athensSpring", children: [spring.ada, spring.ben],
                  events: [], reminder: reminder(1, 3, 30),
                  noteTimes: [DateComponents(year: 2026, month: 3, day: 15, hour: 3, minute: 30)],
                  zone: athens, firstWeekday: 2, now: athensSpring),
            // Sunday 03:30 on 25 October 2026 is read twice. The golden holds the wall-clock time only; which of the
            // two moments is due is `weekly-reminder.json`'s, through `nextDates`.
            Input(name: "athensAutumn", children: [try family(athensAutumn, athens).ada], events: [],
                  reminder: reminder(1, 3, 30), noteTimes: [], zone: athens, firstWeekday: 2, now: athensAutumn),
            // Lord Howe's clocks go from 02:00 to 02:30 on Sunday 4 October 2026: 02:15 is due at 02:30.
            Input(name: "lordHowe", children: [try family(lordHowe, howe).ada], events: [],
                  reminder: reminder(1, 2, 15), noteTimes: [], zone: howe, firstWeekday: 1, now: lordHowe),
            // This Saturday's note was set for 10:00 and it is 09:00: it hasn't arrived, so it stays waiting.
            Input(name: "dueLaterToday", children: [plain.ada], events: [], reminder: reminder(7, 10, 0),
                  noteTimes: [(2026, 11, 21), (2026, 11, 28), (2026, 12, 5), (2026, 12, 12)].map {
                      DateComponents(year: $0.0, month: $0.1, day: $0.2, hour: 10, minute: 0)
                  },
                  zone: utc, firstWeekday: 2, now: saturdayMorning),
            // A note time saved in a time Athens skips (03:30 on 29 March 2026, saved before a zone change), read back
            // as `Calendar.date(from:)` reads it, a quarter of an hour after the jump: the note has not arrived, so
            // today's at 10:00 is waiting.
            Input(name: "savedTimeInAGap", children: [try family(afterTheJump, athens).ada], events: [],
                  reminder: reminder(1, 10, 0),
                  noteTimes: [DateComponents(year: 2026, month: 3, day: 29, hour: 3, minute: 30)],
                  zone: athens, firstWeekday: 2, now: afterTheJump)
        ]
    }

    /// `yyyy-MM-ddTHH:mm`, the wall clock with no zone.
    private static func text(_ time: DateComponents) throws -> String {
        guard let year = time.year, let month = time.month, let day = time.day, let hour = time.hour,
              let minute = time.minute
        else { throw ContractValueError(text: "\(time)") }
        return String(format: "%04d-%02d-%02dT%02d:%02d", year, month, day, hour, minute)
    }
}

/// The fixture catalog as a repository.
private struct FixtureContent: ContentRepository {
    let catalog: ContentCatalog

    func fetchCatalog() async throws -> ContentCatalog { catalog }
}

/// The reminder and the note times a scenario starts from, and what the run saves.
private actor RecordedSettings: ReminderSettingsRepository {
    private var reminder: WeeklyReminder
    private var times: [DateComponents]

    init(reminder: WeeklyReminder, times: [DateComponents]) {
        self.reminder = reminder
        self.times = times
    }

    func fetch() async -> WeeklyReminder { reminder }
    func save(_ reminder: WeeklyReminder) async { self.reminder = reminder }
    func noteTimes() async -> [DateComponents] { times }
    func saveNoteTimes(_ times: [DateComponents]) async { self.times = times }
    func deleteAll() async { times = [] }
}

/// Notifications allowed; keeps what was set.
private actor AllowedScheduler: NotificationScheduler {
    private(set) var pending: [PendingReminder] = []

    func authorization() async -> NotificationAuthorization { .allowed }
    func requestAuthorization() async -> Bool { true }
    func replacePending(with reminders: [PendingReminder]) async { pending = reminders }
    func removeDelivered() async {}
}

/// The words of the note as Android's replay writes them: the quest's English title, after the child's name.
private struct EnglishReminderText: ReminderTextProvider {
    func title() -> String { "This week's quest" }
    func body(questTitle: LocalizedText, childName: String?) -> String {
        [childName, questTitle.en].compactMap(\.self).joined(separator: " · ")
    }
}

/// No photo is asked for: the scheduler loads none.
private struct NoPhotos: PhotoStore {
    struct Unused: Error {}
    func save(_ imageData: Data) async throws -> String { throw Unused() }
    func thumbnail(id: String, maxPixelSize: Int) async -> Data? { nil }
    func storedData(id: String) async throws -> Data { throw Unused() }
    func adopt(_ jpeg: Data) async throws -> String { throw Unused() }
    func delete(id: String) async {}
    func deleteAll() async {}
    func storedPhotos() async throws -> [StoredPhoto] { [] }
    func readablePhotos(among ids: Set<String>) async throws -> Set<String> { [] }
}

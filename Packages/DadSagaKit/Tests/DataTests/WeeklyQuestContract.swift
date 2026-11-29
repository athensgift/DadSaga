import ContractCatalogSupport
import ContractTestSupport
@testable import Domain
import ContractDomainSupport
import Foundation

/// `contract/rules/weekly-quest.json`: `WeeklyQuest`'s rank, pick and `isDone` on the fixture catalog (ADR-0072,
/// ADR-0082 §2), and on three valid cases laid over it. A rank is 16 hex digits; a week is the one containing `date`;
/// a missing `questID` is no quest; the first weekday is an input, 1 = Sunday.
struct WeeklyQuestContract: Codable, Equatable {
    struct Rank: Codable, Equatable {
        let childID: String
        let questID: String
        let rank: String
    }

    struct Week: Codable, Equatable {
        let date: String
        let questID: String?
    }

    struct Run: Codable, Equatable {
        let name: String
        let overlay: String?
        let childID: String
        let birthDay: String?
        let family: UnlockRulesContract.Family
        let zone: String
        let firstWeekday: Int
        let weeks: [Week]
    }

    /// The same weeks under another calendar system, which the app may be handed: the answer is the Gregorian one.
    struct OtherCalendar: Codable, Equatable {
        let calendar: String
        let childID: String
        let birthDay: String?
        let family: UnlockRulesContract.Family
        let zone: String
        let firstWeekday: Int
        let weeks: [Week]
    }

    struct Done: Codable, Equatable {
        let name: String
        let questID: String
        let childID: String
        let zone: String
        let firstWeekday: Int
        let date: String
        let events: [EventCase]
        let done: Bool
    }

    let ranks: [Rank]
    let picks: [Run]
    let calendars: [OtherCalendar]
    let done: [Done]

    static func recorded() async throws -> WeeklyQuestContract {
        var catalogs: [String: ContentCatalog] = [:]
        for overlay in Set(runCases.compactMap(\.overlay)) {
            catalogs[overlay] = try await ContractCatalog.load(overlay: overlay)
        }
        let fixture = try await ContractCatalog.load()
        let picks = try runCases.map { item in
            try run(item, catalog: item.overlay.flatMap { catalogs[$0] } ?? fixture)
        }
        let first = runCases[0]
        return try WeeklyQuestContract(
            ranks: rankChildren.flatMap { child in
                rankQuests.map { questID in
                    Rank(childID: child, questID: questID,
                         rank: ContractValues.hashText(WeeklyQuest.rank(quest(questID), childID: SagaCases.id(child))))
                }
            },
            picks: picks,
            calendars: ["buddhist", "hebrew", "persian", "chinese"].map { name in
                let calendar = try ContractValues.calendar(name, zone: first.zone, firstWeekday: first.firstWeekday)
                let around = RunCase(name: first.name, childID: first.childID, birthDay: first.birthDay,
                                     family: first.family, zone: first.zone, firstWeekday: first.firstWeekday,
                                     from: "2025-02-13", count: 16)
                return OtherCalendar(
                    calendar: name, childID: first.childID, birthDay: first.birthDay, family: first.family,
                    zone: first.zone, firstWeekday: first.firstWeekday,
                    weeks: try weeks(around, calendar: calendar, catalog: fixture)
                )
            },
            done: try doneCases(fixture)
        )
    }

    // MARK: Ranks

    /// Only digits, where case can't matter; the unit test's child; Apple's example; the runs' children.
    static let rankChildren = [
        "00000000-0000-0000-0000-000000000000", "11111111-2222-3333-4444-555555555555",
        "E621E1F8-C36C-495A-93FC-0C247A3E6E5F", only, twin, santiago, havana
    ]

    /// World 1's quests; two that differ in their last character; a 2-, 3- and 4-byte character; one accent as NFC
    /// and as NFD, which hash apart since neither side normalises; an empty id; a long one.
    static let rankQuests = [
        "q-w1-rock", "q-w1-walk", "q-w1-hum", "q-w1-chores", "q-w1-nap", "q-w0-pack-a", "q-w0-pack-b", "q-βόλτα",
        "q-€", "q-🚀", "q-\u{E9}", "q-e\u{301}", "", "q-" + String(repeating: "long-", count: 23) + "id"
    ]

    private static func quest(_ id: String) -> Quest {
        Quest(id: id, worldID: "w1-nest", title: LocalizedText(el: id, en: id),
              description: LocalizedText(el: id, en: id), skill: .care, xp: 1, minAgeMonths: 0)
    }

    // MARK: Picks

    struct RunCase {
        let name: String
        var overlay: String?
        let childID: String
        let birthDay: String?
        let family: UnlockRulesContract.Family
        let zone: String
        let firstWeekday: Int
        /// The run's weeks: `count` of them from the week holding `from`, then the weeks holding each of `days`.
        let from: String
        let count: Int
        var days: [String] = []
    }

    static let only = "A1B2C3D4-E5F6-4A7B-8C9D-0E1F2A3B4C5D"
    static let twin = "F1E2D3C4-B5A6-4978-8695-A4B3C2D1E0F9"
    static let santiago = "5A000000-0000-4000-8000-00000000C001"
    static let havana = "4A000000-0000-4000-8000-00000000C002"
    private static let unborn = "B0B00000-0000-4000-8000-00000000C003"
    private static let other = "0C000000-0000-4000-8000-00000000C004"

    private static func family(_ partner: Bool, _ older: Bool = false, _ younger: Bool = false)
        -> UnlockRulesContract.Family {
        UnlockRulesContract.Family(hasPartner: partner, hasOlderSibling: older, hasYoungerSibling: younger)
    }

    /// The runs of contract/README.md's "Ids, hashes and ties", each a trap of its own.
    static let runCases: [RunCase] = [
        // A year: six weeks before the birth week, the birth week's World 1 card, the pool growing at 1, 3, 8, 9 and
        // 11 months, World 2 from 6 months with its evergreens carried, nothing from 12 months, three clock changes.
        RunCase(name: "onlyChild", childID: only, birthDay: "2025-03-13", family: family(true), zone: "Europe/Athens",
                firstWeekday: 2, from: "2025-01-30", count: 64),
        RunCase(name: "twin", childID: twin, birthDay: "2025-03-13", family: family(true), zone: "Europe/Athens",
                firstWeekday: 2, from: "2025-03-13", count: 26),
        // Not born yet: week number mod the pool, by floor, below zero too: week -81 (a multiple of 3), week -1 (mod 3
        // gives 2 by floor, 1 by `abs`) and week 0.
        RunCase(name: "unbornAlone", childID: unborn, birthDay: nil, family: family(false), zone: "America/New_York",
                firstWeekday: 1, from: "2025-09-28", count: 10, days: ["1999-06-15", "2000-12-24", "2001-01-01"]),
        RunCase(name: "unbornWithPartner", childID: unborn, birthDay: nil, family: family(true),
                zone: "America/New_York", firstWeekday: 1, from: "2025-09-28", count: 10,
                days: ["1999-06-15", "2000-12-24", "2001-01-01"]),
        // Six months on Sunday 7 September 2025, a midnight the clocks skipped.
        RunCase(name: "santiagoSkippedMidnight", childID: santiago, birthDay: "2025-03-07",
                family: family(true, false, true), zone: "America/Santiago", firstWeekday: 1, from: "2025-03-07",
                count: 53),
        // Three months on Sunday 9 March 2025, a midnight the clocks skipped.
        RunCase(name: "havanaSkippedMidnight", childID: havana, birthDay: "2024-12-09",
                family: family(true, true, false), zone: "America/Havana", firstWeekday: 1, from: "2024-12-09",
                count: 53),
        RunCase(name: "bornOnTheWeeksFirstDay", childID: only, birthDay: "2025-06-02", family: family(false),
                zone: "Europe/Athens", firstWeekday: 2, from: "2025-05-26", count: 3),
        RunCase(name: "bornOnTheWeeksLastDay", childID: only, birthDay: "2025-06-08", family: family(false),
                zone: "Europe/Athens", firstWeekday: 2, from: "2025-06-01", count: 3),
        RunCase(name: "saturdayFirst", childID: other, birthDay: "2025-01-01", family: family(true, true, true),
                zone: "UTC", firstWeekday: 7, from: "2025-01-01", count: 12),
        RunCase(name: "pastTheContent", childID: other, birthDay: "2015-05-05", family: family(true),
                zone: "Europe/Athens", firstWeekday: 2, from: "2025-06-01", count: 3),
        RunCase(name: "noWorldBeforeBirthUnborn", overlay: "valid/no-world-before-birth", childID: unborn,
                birthDay: nil, family: family(true), zone: "Europe/Athens", firstWeekday: 2, from: "2025-06-05",
                count: 2),
        RunCase(name: "noWorldBeforeBirthBorn", overlay: "valid/no-world-before-birth", childID: other,
                birthDay: "2025-06-12", family: family(true), zone: "Europe/Athens", firstWeekday: 2,
                from: "2025-06-05", count: 2),
        RunCase(name: "onlyARetiredQuest", overlay: "valid/world-with-only-a-retired-quest", childID: only,
                birthDay: "2025-03-13", family: family(false), zone: "Europe/Athens", firstWeekday: 2,
                from: "2025-09-15", count: 10),
        RunCase(name: "openEndedLastWorld", overlay: "valid/open-ended-last-world", childID: other,
                birthDay: "2023-01-10", family: family(true), zone: "Europe/Athens", firstWeekday: 2,
                from: "2025-11-12", count: 1)
    ]

    private static func run(_ item: RunCase, catalog: ContentCatalog) throws -> Run {
        let calendar = try ContractValues.calendar(zone: item.zone, firstWeekday: item.firstWeekday)
        return Run(
            name: item.name, overlay: item.overlay, childID: item.childID, birthDay: item.birthDay,
            family: item.family, zone: item.zone, firstWeekday: item.firstWeekday,
            weeks: try weeks(item, calendar: calendar, catalog: catalog)
        )
    }

    private static func weeks(_ item: RunCase, calendar: Calendar, catalog: ContentCatalog) throws -> [Week] {
        let child = Child(id: SagaCases.id(item.childID), name: "",
                          birthDay: try item.birthDay.map(CalendarDay.init(contract:)))
        let facts = FamilyFacts(hasPartner: item.family.hasPartner, hasOlderSibling: item.family.hasOlderSibling,
                                hasYoungerSibling: item.family.hasYoungerSibling)
        return try weekDates(item).map { date in
            let week = WeeklyQuest.week(containing: date, calendar: calendar)
            let quest = WeeklyQuest.pick(for: child, family: facts, in: catalog, week: week, calendar: calendar)
            return Week(date: try ContractValues.instantText(date), questID: quest?.id)
        }
    }

    /// Noon on the fourth day of each of the run's weeks, so no week's date sits near a clock change.
    static func weekDates(_ item: RunCase) throws -> [Date] {
        let zone = try ContractValues.zone(item.zone)
        let calendar = try ContractValues.calendar(zone: item.zone, firstWeekday: item.firstWeekday)
        let firstDay = { (day: CalendarDay) in
            CalendarDay(WeeklyQuest.week(containing: day.start(in: zone), calendar: calendar).start, in: zone)
        }
        let start = firstDay(try CalendarDay(contract: item.from))
        let days = (0..<item.count).map { start.adding(days: 7 * $0) }
            + (try item.days.map { firstDay(try CalendarDay(contract: $0)) })
        return days.map { $0.adding(days: 3).start(in: zone).addingTimeInterval(12 * 3600) }
    }

    // MARK: Done

    // swiftlint:disable large_tuple
    private struct DoneCase {
        let name: String
        let questID: String
        let zone: String
        let firstWeekday: Int
        let date: String
        /// Each event: its kind and content id, whether it is the sibling's, and its instant from the week's start
        /// (or, when `fromEnd`, from its end).
        let events: [(kind: String, contentID: String, sibling: Bool, fromEnd: Bool, seconds: Double)]
    }

    // swiftlint:enable large_tuple

    private static let doneCaseList: [DoneCase] = [
        DoneCase(name: "noEvents", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: []),
        DoneCase(name: "midWeek", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("quest", "q-w1-rock", false, false, 200_000)]),
        DoneCase(name: "atTheStart", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("quest", "q-w1-rock", false, false, 0)]),
        DoneCase(name: "aSecondBeforeTheEnd", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("quest", "q-w1-rock", false, true, -1)]),
        DoneCase(name: "atTheEnd", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("quest", "q-w1-rock", false, true, 0)]),
        DoneCase(name: "aSecondBeforeTheStart", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("quest", "q-w1-rock", false, false, -1)]),
        DoneCase(name: "aSiblings", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("quest", "q-w1-rock", true, false, 3600)]),
        DoneCase(name: "anotherQuest", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("quest", "q-w1-walk", false, false, 3600)]),
        DoneCase(name: "underAFormerID", questID: "q-w2-wait", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("quest", "q-w2-pause", false, false, 3600)]),
        DoneCase(name: "aBossOfTheSameID", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-06-11T09:00:00Z", events: [("boss", "q-w1-rock", false, false, 3600)]),
        // 26 October 2025: a 169-hour week, an entry in its last hour.
        DoneCase(name: "aLongWeeksLastHour", questID: "q-w1-rock", zone: "Europe/Athens", firstWeekday: 2,
                 date: "2025-10-22T12:00:00Z", events: [("quest", "q-w1-rock", false, true, -1800)]),
        // Havana's week starting at 01:00 on 9 March 2025.
        DoneCase(name: "aSkippedMidnightsStart", questID: "q-w1-rock", zone: "America/Havana", firstWeekday: 1,
                 date: "2025-03-11T17:00:00Z", events: [("quest", "q-w1-rock", false, false, 0)]),
        DoneCase(name: "aSecondBeforeASkippedMidnightsStart", questID: "q-w1-rock", zone: "America/Havana",
                 firstWeekday: 1, date: "2025-03-11T17:00:00Z", events: [("quest", "q-w1-rock", false, false, -1)])
    ]

    private static func doneCases(_ catalog: ContentCatalog) throws -> [Done] {
        let child = SagaCases.firstChild
        return try doneCaseList.enumerated().map { index, item in
            let calendar = try ContractValues.calendar(zone: item.zone, firstWeekday: item.firstWeekday)
            let week = WeeklyQuest.week(containing: try ContractValues.instant(item.date), calendar: calendar)
            let events = try item.events.enumerated().map { number, event in
                try EventCase(kind: event.kind, contentID: event.contentID, index: 0x500 + index * 16 + number,
                              childID: event.sibling ? SagaCases.secondChild : child,
                              date: (event.fromEnd ? week.end : week.start).addingTimeInterval(event.seconds))
            }
            guard let quest = catalog.quest(id: item.questID) else { throw ContractValueError(text: item.questID) }
            return Done(
                name: item.name, questID: item.questID, childID: child.uuidString, zone: item.zone,
                firstWeekday: item.firstWeekday, date: item.date, events: events,
                done: WeeklyQuest.isDone(quest, childID: child, week: week, events: try events.map { try $0.event() })
            )
        }
    }
}

extension EventCase {
    fileprivate init(kind: String, contentID: String, index: Int, childID: UUID, date: Date) throws {
        let id = SagaCases.id(String(format: "00000000-0000-4000-8000-%012X", index))
        let event = EventCase(id: id.uuidString, authorID: SagaCases.dad.uuidString, kind: kind, contentID: contentID,
                              childID: childID.uuidString, date: try ContractValues.instantText(date), note: nil,
                              photoIDs: [])
        _ = try event.event()
        self = event
    }
}

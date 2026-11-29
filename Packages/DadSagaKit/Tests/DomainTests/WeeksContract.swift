import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/weeks.json`: `WeeklyQuest.week(containing:calendar:)` and `weekNumber(of:calendar:)`, the week
/// boundaries every weekly rule stands on (ADR-0023). The first weekday is an input, 1 = Sunday as Foundation counts
/// (ADR-0084 §7): which one a locale gives is the platform's data, not the rule's.
struct WeeksContract: Codable, Equatable {
    struct Week: Codable, Equatable {
        let zone: String
        let firstWeekday: Int
        let date: String
        let start: String
        let end: String
        /// `end - start`: 604800 but for a week with a clock change or a skipped day in it.
        let seconds: Int
        let number: Int
    }

    /// The same week under the calendar systems a phone may be set to: the app passes the phone's calendar.
    struct OtherCalendar: Codable, Equatable {
        let calendar: String
        let zone: String
        let firstWeekday: Int
        let date: String
        let start: String
        let end: String
    }

    let weeks: [Week]
    let calendars: [OtherCalendar]

    static func recorded() throws -> WeeksContract {
        try WeeksContract(
            weeks: weekCases.map { zone, firstWeekday, text in
                let calendar = try calendar(.gregorian, zone: zone, firstWeekday: firstWeekday)
                let week = WeeklyQuest.week(containing: try ContractValues.instant(text), calendar: calendar)
                return Week(
                    zone: zone,
                    firstWeekday: firstWeekday,
                    date: text,
                    start: try ContractValues.instantText(week.start),
                    end: try ContractValues.instantText(week.end),
                    seconds: Int(week.duration),
                    number: WeeklyQuest.weekNumber(of: week, calendar: calendar)
                )
            },
            calendars: calendarCases.map { name, zone, firstWeekday, text in
                let identifier = try identifier(name)
                let calendar = try calendar(identifier, zone: zone, firstWeekday: firstWeekday)
                let week = WeeklyQuest.week(containing: try ContractValues.instant(text), calendar: calendar)
                return OtherCalendar(
                    calendar: name,
                    zone: zone,
                    firstWeekday: firstWeekday,
                    date: text,
                    start: try ContractValues.instantText(week.start),
                    end: try ContractValues.instantText(week.end)
                )
            }
        )
    }

    /// A calendar as the app gets one: its time zone set, then its first weekday, last, since a locale could reset it.
    static func calendar(_ identifier: Calendar.Identifier, zone: String, firstWeekday: Int) throws -> Calendar {
        var calendar = Calendar(identifier: identifier)
        calendar.timeZone = try contractZone(zone)
        calendar.firstWeekday = firstWeekday
        return calendar
    }

    static let calendarNames: [String: Calendar.Identifier] = [
        "iso8601": .iso8601, "buddhist": .buddhist, "japanese": .japanese, "persian": .persian, "hebrew": .hebrew,
        "islamicUmmAlQura": .islamicUmmAlQura, "islamicCivil": .islamicCivil, "chinese": .chinese, "indian": .indian,
        "coptic": .coptic, "ethiopicAmeteMihret": .ethiopicAmeteMihret, "republicOfChina": .republicOfChina
    ]

    static func identifier(_ name: String) throws -> Calendar.Identifier {
        guard let identifier = calendarNames[name] else { throw ContractValueError(text: name) }
        return identifier
    }

    // swiftlint:disable large_tuple
    private static let weekCases: [(String, Int, String)] = everyFirstWeekday + boundaries + skippedMidnights
        + repeatedMidnights + shortAndLongWeeks + skippedDays + numbers

    /// A Wednesday in Athens under each first weekday.
    private static let everyFirstWeekday = (1...7).map { ("Europe/Athens", $0, "2025-06-11T09:00:00Z") }

    /// On a week's start and a second before; the local day, not UTC's; across a new year.
    private static let boundaries: [(String, Int, String)] = [
        ("Europe/Athens", 2, "2025-06-08T21:00:00Z"), ("Europe/Athens", 2, "2025-06-08T20:59:59Z"),
        ("Pacific/Auckland", 2, "2025-06-08T12:30:00Z"), ("UTC", 2, "2025-06-08T12:30:00Z"),
        ("America/Los_Angeles", 1, "2025-06-09T06:30:00Z"), ("America/Los_Angeles", 2, "2025-06-09T06:30:00Z"),
        ("Europe/Athens", 2, "2025-12-31T12:00:00Z"), ("Europe/Athens", 1, "2026-01-01T12:00:00Z")
    ]

    /// A week whose first midnight a clock change skips.
    private static let skippedMidnights: [(String, Int, String)] = [
        ("America/Santiago", 1, "2025-09-07T04:00:00Z"), ("America/Santiago", 1, "2025-09-07T03:59:59Z"),
        ("America/Santiago", 1, "2025-09-10T15:00:00Z"), ("America/Havana", 1, "2025-03-09T05:00:00Z"),
        ("America/Havana", 1, "2025-03-09T04:59:59Z"), ("Asia/Beirut", 1, "2025-03-30T12:00:00Z"),
        ("Africa/Cairo", 6, "2025-04-25T12:00:00Z"), ("America/Sao_Paulo", 1, "2018-11-07T12:00:00Z"),
        ("Asia/Tehran", 2, "2021-03-24T12:00:00Z")
    ]

    /// A week whose first midnight comes twice, and weeks that start just after a repeated hour.
    private static let repeatedMidnights: [(String, Int, String)] = [
        ("America/Havana", 1, "2025-11-02T04:00:00Z"), ("America/Havana", 1, "2025-11-02T05:30:00Z"),
        ("America/Havana", 1, "2025-11-02T03:59:59Z"), ("Africa/Cairo", 6, "2025-10-31T12:00:00Z"),
        ("America/Sao_Paulo", 1, "2019-02-20T12:00:00Z"), ("Asia/Beirut", 1, "2025-10-26T12:00:00Z")
    ]

    /// A clock change inside the week: 167 or 169 hours, 167.5 at Lord Howe.
    private static let shortAndLongWeeks: [(String, Int, String)] = [
        ("America/Santiago", 2, "2025-09-03T15:00:00Z"), ("America/Santiago", 7, "2025-04-05T15:00:00Z"),
        ("Asia/Beirut", 2, "2025-03-26T12:00:00Z"), ("Asia/Beirut", 1, "2025-10-22T12:00:00Z"),
        ("Africa/Cairo", 7, "2025-04-23T12:00:00Z"), ("Africa/Cairo", 7, "2025-10-29T12:00:00Z"),
        ("America/New_York", 1, "2025-03-12T12:00:00Z"), ("America/New_York", 1, "2025-11-05T12:00:00Z"),
        ("Europe/Athens", 2, "2025-03-26T12:00:00Z"), ("Europe/Athens", 2, "2025-10-22T12:00:00Z"),
        ("Australia/Lord_Howe", 2, "2025-10-01T00:00:00Z"), ("America/Sao_Paulo", 1, "2019-02-13T12:00:00Z"),
        ("Asia/Tehran", 7, "2021-03-24T12:00:00Z")
    ]

    /// Samoa and Tokelau skipped Friday 30 December 2011: the weeks that start right after it. The week the day is
    /// missing from isn't here: Foundation ends it a day late, over the next week's start (contract/README.md).
    private static let skippedDays: [(String, Int, String)] = ["Pacific/Apia", "Pacific/Fakaofo"].flatMap { zone in
        [(zone, 1, "2011-12-31T12:00:00Z"), (zone, 7, "2011-12-31T12:00:00Z")]
    }

    /// The fixed day's week is 0, the one before it -1, years before it negative; the fixed day is the same everywhere.
    private static let numbers: [(String, Int, String)] = [
        ("UTC", 2, "2001-01-01T00:00:00Z"), ("UTC", 2, "2000-12-31T23:59:59Z"), ("UTC", 2, "1999-06-15T12:00:00Z"),
        ("UTC", 2, "2026-11-18T12:00:00Z"), ("Pacific/Kiritimati", 1, "2001-01-01T00:00:00Z"),
        ("Pacific/Pago_Pago", 1, "2000-12-31T12:00:00Z")
    ]

    /// Every calendar system on a plain week, then each at a year boundary of its own.
    private static let calendarCases: [(String, String, Int, String)] = calendarNames.keys.sorted().map {
        ($0, "Europe/Athens", 2, "2025-06-11T09:00:00Z")
    } + [
        ("persian", "Asia/Tehran", 7, "2025-03-20T12:00:00Z"), ("japanese", "Asia/Tokyo", 1, "2019-05-01T03:00:00Z"),
        ("hebrew", "Asia/Jerusalem", 1, "2025-09-23T12:00:00Z"),
        ("islamicUmmAlQura", "Asia/Riyadh", 1, "2025-06-26T12:00:00Z")
    ]
    // swiftlint:enable large_tuple
}

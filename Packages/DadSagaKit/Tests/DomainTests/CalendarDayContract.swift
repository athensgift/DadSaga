import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/calendar-day.json`: `CalendarDay` on the days that trap a port (contract/README.md, "Dates, time
/// zones and weeks"). Each case holds its inputs and the Swift core's answer; Android answers the same inputs.
///
/// Every case that goes through a time zone is on or after 1583-01-01: Foundation's Gregorian calendar is Julian before
/// 15 October 1582, `java.time` is not. The month cases are pure and take any year, below 0 too.
struct CalendarDayContract: Codable, Equatable {
    struct Validity: Codable, Equatable {
        let year: Int
        let month: Int
        let day: Int
        let isValid: Bool
    }

    struct DayOfInstant: Codable, Equatable {
        let date: String
        let zone: String
        let day: String
    }

    struct Start: Codable, Equatable {
        let day: String
        let zone: String
        let start: String
        /// The day `start` falls on: another day only where the zone skipped the whole day.
        let dayOfStart: String
        /// The day of the second before `start`.
        let dayBefore: String
    }

    struct AddingDays: Codable, Equatable {
        let day: String
        let days: Int
        let result: String
    }

    struct DaysUntil: Codable, Equatable {
        let day: String
        let later: String
        let days: Int
    }

    struct AddingMonths: Codable, Equatable {
        let day: String
        let months: Int
        let result: String
    }

    struct MonthsUntil: Codable, Equatable {
        let day: String
        let later: String
        let months: Int
    }

    let validity: [Validity]
    let instants: [DayOfInstant]
    let starts: [Start]
    let addingDays: [AddingDays]
    let daysUntil: [DaysUntil]
    let addingMonths: [AddingMonths]
    let monthsUntil: [MonthsUntil]

    /// The record, every answer worked out by `CalendarDay` itself.
    static func recorded() throws -> CalendarDayContract {
        try CalendarDayContract(
            validity: validityCases.map { year, month, day in
                Validity(year: year, month: month, day: day, isValid: CalendarDay(year: year, month: month, day: day) != nil)
            },
            instants: instantCases.map { text, zone in
                let day = CalendarDay(try ContractValues.instant(text), in: try ContractValues.zone(zone))
                return DayOfInstant(date: text, zone: zone, day: day.contractText)
            },
            starts: startCases.map { text, identifier in
                let zone = try ContractValues.zone(identifier)
                let start = try CalendarDay(contract: text).start(in: zone)
                return Start(
                    day: text,
                    zone: identifier,
                    start: try ContractValues.instantText(start),
                    dayOfStart: CalendarDay(start, in: zone).contractText,
                    dayBefore: CalendarDay(start.addingTimeInterval(-1), in: zone).contractText
                )
            },
            addingDays: addingDaysCases.map { text, days in
                AddingDays(day: text, days: days, result: try CalendarDay(contract: text).adding(days: days).contractText)
            },
            daysUntil: daysUntilCases.map { text, later in
                DaysUntil(
                    day: text, later: later, days: try CalendarDay(contract: text).days(until: CalendarDay(contract: later))
                )
            },
            addingMonths: addingMonthsCases.map { text, months in
                AddingMonths(
                    day: text, months: months, result: try CalendarDay(contract: text).adding(months: months).contractText
                )
            },
            monthsUntil: monthsUntilCases.map { text, later in
                MonthsUntil(
                    day: text, later: later, months: try CalendarDay(contract: text).months(until: CalendarDay(contract: later))
                )
            }
        )
    }

    // swiftlint:disable large_tuple
    /// Leap rules by century, the proleptic 1500 and the days the 1582 cutover skips, years 0 and below.
    private static let validityCases: [(Int, Int, Int)] = [
        (2025, 2, 28), (2025, 2, 29), (2025, 2, 30), (2024, 2, 29), (2000, 2, 29), (1900, 2, 29), (2100, 2, 29),
        (2400, 2, 29), (1600, 2, 29), (1500, 2, 29), (1582, 10, 10), (0, 2, 29), (-4, 2, 29), (-100, 2, 29),
        (-1, 12, 31), (2025, 4, 30), (2025, 4, 31), (2025, 1, 31), (2025, 1, 32), (2025, 1, 0), (2025, 0, 1),
        (2025, 13, 1), (2025, 12, 31), (2025, 6, -1)
    ]
    // swiftlint:enable large_tuple

    /// Zones ahead and behind, before 1970, the date line, skipped and doubled midnights, a skipped day, +05:45.
    private static let instantCases = [
        ("2025-03-14T11:30:00Z", "Pacific/Auckland"), ("2025-03-14T11:30:00Z", "America/Los_Angeles"),
        ("1969-12-31T23:59:59Z", "UTC"), ("1969-12-31T23:59:59Z", "Asia/Tokyo"),
        ("1960-06-15T03:00:00Z", "America/New_York"),
        ("2025-12-31T10:00:00Z", "Pacific/Kiritimati"), ("2025-12-31T10:00:00Z", "Pacific/Pago_Pago"),
        ("2025-09-07T03:59:59Z", "America/Santiago"), ("2025-09-07T04:00:00Z", "America/Santiago"),
        ("2025-11-02T03:59:59Z", "America/Havana"), ("2025-11-02T04:00:00Z", "America/Havana"),
        ("2025-11-02T04:59:59Z", "America/Havana"), ("2025-11-02T05:00:00Z", "America/Havana"),
        ("2011-12-30T09:59:59Z", "Pacific/Apia"), ("2011-12-30T10:00:00Z", "Pacific/Apia"),
        ("2025-06-30T18:14:59Z", "Asia/Kathmandu"), ("2025-06-30T18:15:00Z", "Asia/Kathmandu"),
        ("2001-01-01T00:00:00Z", "UTC"), ("1583-01-01T12:00:00Z", "UTC")
    ]

    /// Clock changes at, before and after midnight, a day with two midnights, a day a zone skipped.
    private static let startCases = [
        ("2025-03-30", "Europe/Athens"), ("2025-09-07", "America/Santiago"), ("2025-04-05", "America/Santiago"),
        ("2025-04-06", "America/Santiago"), ("2025-03-09", "America/Havana"), ("2025-11-02", "America/Havana"),
        ("2025-03-30", "Asia/Beirut"), ("2025-10-26", "Asia/Beirut"), ("2025-04-25", "Africa/Cairo"),
        ("2025-10-31", "Africa/Cairo"), ("2018-11-04", "America/Sao_Paulo"), ("2019-02-17", "America/Sao_Paulo"),
        ("2021-03-22", "Asia/Tehran"), ("2023-10-01", "America/Asuncion"), ("2011-12-30", "Pacific/Apia"),
        ("2025-03-15", "Pacific/Auckland"), ("2024-02-29", "UTC")
    ]

    private static let addingDaysCases = [
        ("2024-12-31", 1), ("2024-02-28", 1), ("2025-03-01", -1), ("2100-02-28", 1), ("2000-02-28", 1),
        ("1970-01-01", -1), ("2001-01-01", -1), ("2025-06-15", 0), ("2025-01-01", 365_000), ("2025-01-01", -100_000)
    ]

    private static let daysUntilCases = [
        ("2025-06-15", "2025-06-15"), ("2025-06-15", "2025-06-16"), ("2025-06-15", "2025-06-14"),
        ("2025-06-15", "2024-06-14"), ("2024-02-28", "2024-03-01"), ("1969-12-30", "1970-01-02"),
        ("2100-02-28", "2100-03-01"), ("1583-01-01", "2025-01-01"), ("1900-01-01", "2100-01-01")
    ]

    /// Shorter months, leap days, centuries, and floor division where the result is before year 0.
    private static let addingMonthsCases = [
        ("2025-01-31", 1), ("2024-01-31", 1), ("2024-02-29", 12), ("2024-02-29", 48), ("2024-11-15", 14),
        ("2025-03-31", -1), ("1999-12-31", 2), ("2000-02-29", 1200), ("2025-01-31", 1200), ("0000-01-15", -1),
        ("0000-06-30", -7), ("0000-01-31", -12), ("0000-01-31", -13), ("-0001-12-31", 1), ("0001-03-31", -13),
        ("2025-01-15", -24_301), ("2025-05-31", -24_301)
    ]

    /// A month is complete on the day it is reached, the clamped day included; never negative.
    private static let monthsUntilCases = [
        ("2025-01-31", "2025-02-27"), ("2025-01-31", "2025-02-28"), ("2025-01-31", "2025-03-30"),
        ("2025-01-31", "2025-03-31"), ("2025-01-31", "2024-12-01"), ("2025-01-31", "2025-01-31"),
        ("2024-02-29", "2025-02-28"), ("2024-02-29", "2025-03-01"), ("2024-02-29", "2028-02-28"),
        ("2024-02-29", "2028-02-29"), ("2024-01-31", "2024-02-29"), ("2024-03-31", "2024-04-30"),
        ("2024-03-31", "2024-05-30"), ("2024-03-31", "2024-05-31"), ("2000-02-29", "2100-02-28"),
        ("-0001-12-31", "0000-02-29"), ("2025-06-15", "2019-01-01")
    ]
}

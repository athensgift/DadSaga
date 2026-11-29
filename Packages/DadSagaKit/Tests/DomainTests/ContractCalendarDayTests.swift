import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/calendar-day.json`, replayed by Android's suite of the same name. The other tests are the
/// record's own checklist: an edit that drops a trap fails here. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract calendar day", .serialized)
struct ContractCalendarDayTests {
    /// The one test that writes `contract/rules/calendar-day.json`.
    @Test("Given the calendar day cases, when answering them, then it is what contract/rules/calendar-day.json records")
    func recordedDays() throws {
        try Contract.check(try CalendarDayContract.recorded(), at: "rules/calendar-day.json")
    }

    @Test("Given the validity cases, when reading them, then a century leap day is refused and a 400-year one is not")
    func leapCenturies() throws {
        let validity = try CalendarDayContract.recorded().validity
        #expect(validity.contains { $0.year == 1900 && $0.month == 2 && $0.day == 29 && !$0.isValid })
        #expect(validity.contains { $0.year == 2000 && $0.month == 2 && $0.day == 29 && $0.isValid })
        #expect(validity.contains { $0.year < 0 && $0.isValid })
    }

    @Test("Given the month cases, when reading them, then a result falls before year 0")
    func beforeYearZero() throws {
        let record = try CalendarDayContract.recorded()
        #expect(record.addingMonths.contains { $0.result.hasPrefix("-") && !$0.day.hasPrefix("-") })
        #expect(record.addingMonths.contains { $0.months < 0 })
    }

    @Test("Given the instant cases, when reading them, then one is before 1970 and one is in a zone ahead of UTC's day")
    func instantsBefore1970() throws {
        let instants = try CalendarDayContract.recorded().instants
        #expect(instants.contains { $0.date.hasPrefix("1969") && $0.day.hasPrefix("1970") })
        #expect(instants.contains { $0.date.hasPrefix("1960") })
    }

    @Test("Given the start cases, when reading them, then one starts after 00:00, one at the first of two, one skips the day")
    func startTraps() throws {
        let starts = try CalendarDayContract.recorded().starts
        // A start an hour later than midnight in a zone whose midnight was skipped.
        let skipped = try starts.filter { start in
            let zone = try ContractValues.zone(start.zone)
            let date = try ContractValues.instant(start.start)
            return Calendar(identifier: .gregorian).dateComponents(in: zone, from: date).hour != 0
        }
        #expect(skipped.count >= 5)
        #expect(starts.contains { $0.dayOfStart != $0.day })
        // Havana's 2 November 2025: midnight comes twice, and the first is the start.
        let havana = try #require(starts.first { $0.zone == "America/Havana" && $0.day == "2025-11-02" })
        #expect(havana.start == "2025-11-02T04:00:00Z")
    }

    @Test("Given every case through a time zone, when reading its day, then it is on or after 1583-01-01")
    func afterTheCutover() throws {
        let record = try CalendarDayContract.recorded()
        let days = record.instants.map(\.day) + record.starts.map(\.day) + record.addingDays.flatMap { [$0.day, $0.result] }
            + record.daysUntil.flatMap { [$0.day, $0.later] }
        for day in days {
            #expect(day >= "1583-01-01" && !day.hasPrefix("-"), "\(day)")
        }
    }
}

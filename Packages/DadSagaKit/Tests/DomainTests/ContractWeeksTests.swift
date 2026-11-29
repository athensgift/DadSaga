import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/weeks.json`, replayed by Android's suite of the same name. The other tests are the record's own
/// checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract weeks", .serialized)
struct ContractWeeksTests {
    /// The one test that writes `contract/rules/weeks.json`.
    @Test("Given the week cases, when finding each week and its number, then it is what contract/rules/weeks.json records")
    func recordedWeeks() throws {
        try Contract.check(try WeeksContract.recorded(), at: "rules/weeks.json")
    }

    @Test("Given the weeks, when reading them, then every first weekday, a short and a long week and a negative number")
    func traps() throws {
        let weeks = try WeeksContract.recorded().weeks
        #expect(Set(weeks.map(\.firstWeekday)) == Set(1...7))
        #expect(weeks.contains { $0.seconds < 604_800 } && weeks.contains { $0.seconds > 604_800 })
        #expect(weeks.contains { $0.number < 0 } && weeks.contains { $0.number == 0 })
    }

    @Test("Given weeks starting at a skipped or doubled midnight, when reading them, then each starts at its first moment")
    func startsAtAClockChange() throws {
        let weeks = try WeeksContract.recorded().weeks
        let late = try weeks.filter { week in
            let date = try ContractValues.instant(week.start)
            return Calendar(identifier: .gregorian).dateComponents(in: try contractZone(week.zone), from: date).hour != 0
        }
        #expect(!late.isEmpty)
        // Havana's 2 November 2025: the week starts at the first of its two midnights.
        #expect(weeks.contains { $0.zone == "America/Havana" && $0.start == "2025-11-02T04:00:00Z" })
    }

    @Test("Given the calendars a phone may use, when finding a week, then it is the Gregorian one")
    func everyCalendarIsGregorian() throws {
        for other in try WeeksContract.recorded().calendars {
            let gregorian = try WeeksContract.calendar(.gregorian, zone: other.zone, firstWeekday: other.firstWeekday)
            let week = WeeklyQuest.week(containing: try ContractValues.instant(other.date), calendar: gregorian)
            #expect(try ContractValues.instantText(week.start) == other.start, "\(other.calendar)")
            #expect(try ContractValues.instantText(week.end) == other.end, "\(other.calendar)")
        }
    }
}

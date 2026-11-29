import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/weekly-reminder.json`, replayed by Android's suite of the same name. The other tests are the
/// record's own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract weekly reminder", .serialized)
struct ContractWeeklyReminderTests {
    /// The one test that writes `contract/rules/weekly-reminder.json`.
    @Test("Given the reminder cases, when clamping and finding dates, then it is what weekly-reminder.json records")
    func recordedReminders() throws {
        try Contract.check(try WeeklyReminderContract.recorded(), at: "rules/weekly-reminder.json")
    }

    private static let gregorian = Calendar(identifier: .gregorian)

    @Test("Given each weekday under a Monday-first and a Sunday-first week, when finding dates, then both are the same")
    func firstWeekdayChangesNothing() throws {
        let runs = try WeeklyReminderContract.recorded().dates.filter { $0.run.name == "everyWeekday" }
        #expect(Set(runs.map(\.run.reminder.weekday)) == Set(1...7))
        for weekday in 1...7 {
            let answers = runs.filter { $0.run.reminder.weekday == weekday }
            #expect(Set(answers.map(\.run.firstWeekday)) == [1, 2])
            #expect(Set(answers.map(\.dates)).count == 1, "weekday \(weekday)")
        }
    }

    @Test("Given every run, when reading its dates, then they are as many as asked, rising, after the moment asked")
    func countsAndOrder() throws {
        for answer in try WeeklyReminderContract.recorded().dates {
            let dates = try answer.dates.map(ContractValues.instant)
            #expect(dates.count == max(answer.run.count, 0), "\(answer.run)")
            #expect(zip(dates, dates.dropFirst()).allSatisfy { $0 < $1 })
            #expect(try dates.allSatisfy { $0 > (try ContractValues.instant(answer.run.after)) })
        }
    }

    @Test("Given every run, when reading each date where it is, then it is the weekday and time, or a skipped time's jump")
    func wallClock() throws {
        for answer in try WeeklyReminderContract.recorded().dates {
            let zone = try ContractValues.zone(answer.run.zone)
            for date in try answer.dates.map(ContractValues.instant) {
                let parts = Self.gregorian.dateComponents(in: zone, from: date)
                let reminder = answer.run.reminder
                let onTime = parts.weekday == reminder.weekday && parts.hour == reminder.hour
                    && parts.minute == reminder.minute && parts.second == 0
                let jumped = zone.secondsFromGMT(for: date.addingTimeInterval(-1)) != zone.secondsFromGMT(for: date)
                #expect(onTime || jumped, "\(answer.run.name) \(date)")
            }
        }
    }

    @Test("Given every run, when comparing its dates, then each is a week of days on and no two share a week")
    func oneAWeek() throws {
        for answer in try WeeklyReminderContract.recorded().dates {
            let calendar = try ContractValues.calendar(zone: answer.run.zone, firstWeekday: answer.run.firstWeekday)
            let dates = try answer.dates.map(ContractValues.instant)
            for (earlier, later) in zip(dates, dates.dropFirst()) {
                let days = CalendarDay(earlier, in: calendar.timeZone).days(until: CalendarDay(later, in: calendar.timeZone))
                #expect(days == 7, "\(answer.run.name) \(earlier) \(later)")
                #expect(WeeklyQuest.week(containing: earlier, calendar: calendar)
                    != WeeklyQuest.week(containing: later, calendar: calendar), "\(answer.run.name) \(earlier)")
            }
        }
    }

    @Test("Given the runs across clock changes, when measuring the gaps, then some are not 7 × 24 hours")
    func neverEverySevenDays() throws {
        let changes = ["athensSpring", "athensAutumn", "newYorkSpring", "newYorkAutumn", "havana", "santiago", "lordHowe"]
        let answers = try WeeklyReminderContract.recorded().dates
        for name in changes {
            let gaps = try answers.filter { $0.run.name == name }.flatMap { answer in
                let dates = try answer.dates.map(ContractValues.instant)
                return zip(dates, dates.dropFirst()).map { $1.timeIntervalSince($0) }
            }
            #expect(gaps.contains { $0 != 604_800 }, "\(name)")
        }
    }

    @Test("Given the calendars a phone may use, when finding dates, then they are the Gregorian ones")
    func everyCalendarIsGregorian() throws {
        for other in try WeeklyReminderContract.recorded().calendars {
            #expect(try WeeklyReminderContract.answer(other.run, calendar: "gregorian") == other.dates, "\(other.calendar)")
        }
    }

    @Test("Given the made reminders, when reading them, then every value is clamped and the setters clamp alike")
    func clamped() throws {
        for made in try WeeklyReminderContract.recorded().reminders {
            #expect((1...7).contains(made.made.weekday) && (0...23).contains(made.made.hour)
                && (0...59).contains(made.made.minute))
            #expect(made.set.weekday == made.made.weekday && made.set.hour == made.made.hour
                && made.set.minute == made.made.minute)
        }
    }
}

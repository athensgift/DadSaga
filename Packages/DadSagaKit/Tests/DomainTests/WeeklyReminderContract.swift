import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/weekly-reminder.json`: `WeeklyReminder`'s clamping and `nextDates(after:count:calendar:)`, the dates
/// of the one weekly note (ADR-0024). The weekday is Foundation's, 1 = Sunday … 7 = Saturday; Android maps it to
/// `DayOfWeek` in one place (ADR-0084 §7). Each date is found at its wall-clock time, never 7 × 24 hours on.
struct WeeklyReminderContract: Codable, Equatable {
    /// A reminder as the golden writes it.
    struct Reminder: Codable, Equatable, Sendable {
        let isEnabled: Bool
        let weekday: Int
        let hour: Int
        let minute: Int
        let wasOffered: Bool

        init(isEnabled: Bool = true, weekday: Int, hour: Int, minute: Int, wasOffered: Bool = false) {
            self.isEnabled = isEnabled
            self.weekday = weekday
            self.hour = hour
            self.minute = minute
            self.wasOffered = wasOffered
        }

        init(_ reminder: WeeklyReminder) {
            self.init(isEnabled: reminder.isEnabled, weekday: reminder.weekday, hour: reminder.hour,
                      minute: reminder.minute, wasOffered: reminder.wasOffered)
        }

        /// Through the initialiser, which clamps.
        var made: WeeklyReminder {
            WeeklyReminder(isEnabled: isEnabled, weekday: weekday, hour: hour, minute: minute, wasOffered: wasOffered)
        }
    }

    /// The raw values, the reminder the initialiser makes of them, and `.default` with `weekday`, `hour` and `minute`
    /// set one after another (Swift's `didSet`).
    struct Made: Codable, Equatable {
        let input: Reminder
        let made: Reminder
        let set: Reminder
    }

    /// One question to `nextDates`.
    struct Run: Codable, Equatable, Sendable {
        let name: String
        let reminder: Reminder
        let zone: String
        let firstWeekday: Int
        let after: String
        let count: Int
    }

    struct Dates: Codable, Equatable {
        let run: Run
        let dates: [String]
    }

    /// The same question under another calendar system: the app passes the phone's calendar.
    struct OtherCalendar: Codable, Equatable {
        let calendar: String
        let run: Run
        let dates: [String]
    }

    let `default`: [Reminder]
    let reminders: [Made]
    let dates: [Dates]
    let calendars: [OtherCalendar]

    static func recorded() throws -> WeeklyReminderContract {
        try WeeklyReminderContract(
            default: [Reminder(.default)],
            reminders: WeeklyReminderCases.madeCases.map { input in
                var set = WeeklyReminder.default
                set.weekday = input.weekday
                set.hour = input.hour
                set.minute = input.minute
                return Made(input: input, made: Reminder(input.made), set: Reminder(set))
            },
            dates: WeeklyReminderCases.runs.map { run in
                Dates(run: run, dates: try answer(run, calendar: "gregorian"))
            },
            calendars: WeeklyReminderCases.calendarNames.flatMap { name in
                try WeeklyReminderCases.calendarRuns.map { run in
                    OtherCalendar(calendar: name, run: run, dates: try answer(run, calendar: name))
                }
            }
        )
    }

    static func answer(_ run: Run, calendar name: String) throws -> [String] {
        let calendar = try ContractValues.calendar(name, zone: run.zone, firstWeekday: run.firstWeekday)
        return try run.reminder.made
            .nextDates(after: try ContractValues.instant(run.after), count: run.count, calendar: calendar)
            .map(ContractValues.instantText)
    }
}

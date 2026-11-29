import Foundation

/// The cases of `contract/rules/weekly-reminder.json`. Every instant is in the past, so a new time zone database
/// changes none of them (contract/README.md). Weekdays: 1 = Sunday, 7 = Saturday.
enum WeeklyReminderCases {
    typealias Reminder = WeeklyReminderContract.Reminder
    typealias Run = WeeklyReminderContract.Run

    /// The scheduler asks for four (`DefaultScheduleWeeklyRemindersUseCase.weeksAhead`, Application's), so most runs do.
    static let scheduled = 4

    // MARK: Clamping

    static let madeCases: [Reminder] = {
        let weekdays = [Int(Int32.min), -1, 0, 1, 4, 7, 8, Int(Int32.max)].map {
            Reminder(weekday: $0, hour: 10, minute: 0)
        }
        let hours = [-1, 0, 12, 23, 24].map { Reminder(weekday: 3, hour: $0, minute: 0) }
        let minutes = [-1, 0, 30, 59, 60].map { Reminder(weekday: 3, hour: 10, minute: $0) }
        let flags = [
            Reminder(isEnabled: false, weekday: 2, hour: 8, minute: 15, wasOffered: true),
            Reminder(isEnabled: true, weekday: 2, hour: 8, minute: 15, wasOffered: false)
        ]
        return weekdays + hours + minutes + [Reminder(weekday: 9, hour: 25, minute: -3)] + flags
    }()

    // MARK: Dates

    static let runs: [Run] = everyWeekday + onTheDay + farZones + athens + newYork + havana + santiago + lordHowe + nuuk
        + controls + years + counts + disabled + unitTests

    /// A reminder on `weekday` at `hour:minute`, on.
    private static func at(_ weekday: Int, _ hour: Int, _ minute: Int) -> Reminder {
        Reminder(weekday: weekday, hour: hour, minute: minute)
    }

    private static func run(
        _ name: String, _ reminder: Reminder, _ zone: String, after: String, firstWeekday: Int = 2,
        count: Int = scheduled
    ) -> Run {
        Run(name: name, reminder: reminder, zone: zone, firstWeekday: firstWeekday, after: after, count: count)
    }

    /// Each weekday at 10:00 from Wednesday noon in Athens, under a Monday-first and a Sunday-first week: the first
    /// weekday changes no date.
    private static let everyWeekday: [Run] = (1...7).flatMap { weekday in
        [2, 1].map { first in
            run("everyWeekday", at(weekday, 10, 0), "Europe/Athens", after: "2025-06-11T09:00:00Z", firstWeekday: first)
        }
    }

    /// Wednesday 10:00 in Athens (07:00Z), asked a second before, exactly at and a second after: strictly after.
    private static let onTheDay: [Run] = ["2025-06-11T06:59:59Z", "2025-06-11T07:00:00Z", "2025-06-11T07:00:01Z"]
        .map { run("onTheDay", at(4, 10, 0), "Europe/Athens", after: $0) }

    /// The local day, not UTC's: Thursday 02:00 at Kiritimati and Wednesday 01:00 at Pago Pago, at one instant.
    private static let farZones: [Run] = ["Pacific/Kiritimati", "Pacific/Pago_Pago"].flatMap { zone in
        [4, 5].map { run("farZones", at($0, 10, 0), zone, after: "2025-06-11T12:00:00Z") }
    }

    /// Spring (30 March 2025, 03:00 → 04:00) and autumn (26 October 2025, 04:00 → 03:00): times on each side of the
    /// change, inside it, a whole day on Sunday and Saturday; and Sunday 03:30 asked from inside the repeated hour.
    private static let athens: [Run] = {
        let times = [at(1, 2, 59), at(1, 3, 0), at(1, 3, 30), at(1, 3, 59), at(1, 4, 0), at(1, 10, 0), at(7, 10, 0)]
        let spring = times.map { run("athensSpring", $0, "Europe/Athens", after: "2025-03-19T10:00:00Z") }
        let autumn = times.map { run("athensAutumn", $0, "Europe/Athens", after: "2025-10-15T09:00:00Z") }
        let inside = ["2025-10-26T00:30:00Z", "2025-10-26T01:00:00Z"].map {
            run("athensAutumn", at(1, 3, 30), "Europe/Athens", after: $0)
        }
        return spring + autumn + inside
    }()

    /// Spring (9 March 2025, 02:00 → 03:00) and autumn (2 November 2025, 02:00 → 01:00).
    private static let newYork: [Run] = {
        let springTimes = [at(1, 1, 59), at(1, 2, 0), at(1, 2, 30), at(1, 3, 0), at(1, 10, 0)]
        let spring = springTimes.map {
            run("newYorkSpring", $0, "America/New_York", after: "2025-03-01T15:00:00Z")
        }
        let autumnTimes = [at(1, 0, 59), at(1, 1, 0), at(1, 1, 30), at(1, 1, 59), at(1, 2, 0), at(1, 10, 0)]
        let autumn = autumnTimes.map {
            run("newYorkAutumn", $0, "America/New_York", after: "2025-10-25T15:00:00Z")
        }
        let inside = ["2025-11-02T05:30:00Z", "2025-11-02T06:00:00Z"].map {
            run("newYorkAutumn", at(1, 1, 30), "America/New_York", after: $0)
        }
        return spring + autumn + inside
    }()

    /// Midnight skipped (9 March 2025, 00:00 → 01:00) and repeated (2 November 2025, 01:00 → 00:00).
    private static let havana: [Run] = [(0, 0), (0, 30)].flatMap { time in
        ["2025-03-01T17:00:00Z", "2025-10-25T17:00:00Z"].map {
            run("havana", at(1, time.0, time.1), "America/Havana", after: $0)
        }
    }

    /// Midnight skipped on 7 September 2025; on 6 April 2025 Sunday's midnight goes back to Saturday 23:00.
    private static let santiago: [Run] = [
        run("santiago", at(1, 0, 0), "America/Santiago", after: "2025-08-30T16:00:00Z"),
        run("santiago", at(1, 0, 15), "America/Santiago", after: "2025-08-30T16:00:00Z"),
        run("santiago", at(7, 23, 30), "America/Santiago", after: "2025-03-29T16:00:00Z"),
        run("santiago", at(1, 0, 0), "America/Santiago", after: "2025-03-29T16:00:00Z")
    ]

    /// Half-hour changes: 6 April 2025 (02:00 → 01:30) and 5 October 2025 (02:00 → 02:30).
    private static let lordHowe: [Run] = [
        run("lordHowe", at(1, 1, 45), "Australia/Lord_Howe", after: "2025-03-29T00:00:00Z"),
        run("lordHowe", at(1, 2, 0), "Australia/Lord_Howe", after: "2025-09-27T00:00:00Z"),
        run("lordHowe", at(1, 2, 15), "Australia/Lord_Howe", after: "2025-09-27T00:00:00Z")
    ]

    /// A skipped hour at the end of a day: Saturday 23:00 → Sunday 00:00 on 29 March 2025. Saturday 23:30 that week
    /// is the jump, which reads Sunday 00:00, and the next note is six calendar days on.
    private static let nuuk = [at(7, 23, 30), at(7, 23, 0), at(1, 0, 0)].map {
        run("nuuk", $0, "America/Nuuk", after: "2025-03-20T12:00:00Z")
    }

    /// Zones with no clock change.
    private static let controls: [Run] = ["UTC", "Asia/Tokyo"].flatMap { zone in
        [at(1, 0, 0), at(1, 10, 0), at(7, 23, 59)].map {
            run("controls", $0, zone, after: "2025-06-11T12:00:00Z")
        }
    }

    /// A year of dates at times the clocks skip or repeat: no drift.
    private static let years: [Run] = [
        run("years", at(1, 3, 30), "Europe/Athens", after: "2025-01-01T00:00:00Z", count: 53),
        run("years", at(1, 2, 30), "America/New_York", after: "2025-01-01T00:00:00Z", count: 53),
        run("years", at(1, 1, 30), "America/New_York", after: "2025-01-01T00:00:00Z", count: 53)
    ]

    private static let counts: [Run] = [0, 1, -1, 53].map {
        run("counts", at(7, 10, 0), "Europe/Athens", after: "2025-06-11T09:00:00Z", count: $0)
    }

    /// Off still has dates: the scheduler reads `isEnabled`, not `nextDates`.
    private static let disabled = [
        run("disabled", Reminder(isEnabled: false, weekday: 7, hour: 10, minute: 0), "Europe/Athens",
            after: "2025-06-11T09:00:00Z")
    ]

    /// `WeeklyReminderTests`' four questions.
    private static let unitTests: [Run] = [
        run("unitTests", at(7, 10, 0), "UTC", after: "2026-11-18T12:00:00Z", count: 1),
        run("unitTests", at(7, 10, 0), "UTC", after: "2026-11-21T10:00:00Z", count: 1),
        run("unitTests", at(1, 18, 30), "UTC", after: "2026-11-22T09:00:00Z", count: 1),
        run("unitTests", at(7, 10, 0), "Europe/Athens", after: "2026-10-14T09:00:00Z")
    ]

    // MARK: Calendars

    static let calendarNames = ["buddhist", "chinese", "hebrew", "islamicUmmAlQura", "persian"]

    /// Each weekday, Athens' autumn and New York's spring.
    static let calendarRuns: [Run] = everyWeekday.filter { $0.firstWeekday == 2 }
        + athens.filter { $0.name == "athensAutumn" } + newYork.filter { $0.name == "newYorkSpring" }
}

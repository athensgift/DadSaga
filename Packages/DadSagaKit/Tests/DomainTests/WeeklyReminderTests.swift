import Domain
import Foundation
import Testing

@Suite("WeeklyReminder")
struct WeeklyReminderTests {
    static func calendar(_ zone: String = "UTC") -> Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: zone) ?? .gmt
        calendar.firstWeekday = 2
        return calendar
    }

    static func date(_ month: Int, _ day: Int, _ hour: Int, _ minute: Int = 0, in calendar: Calendar = calendar()) -> Date {
        calendar.date(from: DateComponents(year: 2026, month: month, day: day, hour: hour, minute: minute)) ?? .distantPast
    }

    @Test("Given the default on a Wednesday, when asking for the next date, then it is Saturday at 10:00")
    func nextSaturday() {
        let dates = WeeklyReminder.default.nextDates(after: Self.date(11, 18, 12), count: 1, calendar: Self.calendar())
        #expect(dates == [Self.date(11, 21, 10)])
    }

    @Test("Given Saturday at exactly 10:00, when asking for the next date, then it is the following Saturday")
    func strictlyAfter() {
        let dates = WeeklyReminder.default.nextDates(after: Self.date(11, 21, 10), count: 1, calendar: Self.calendar())
        #expect(dates == [Self.date(11, 28, 10)])
    }

    @Test("Given Sunday 18:30, when asking from Sunday morning, then it is that same evening")
    func customDayAndTime() {
        let reminder = WeeklyReminder(isEnabled: true, weekday: 1, hour: 18, minute: 30, wasOffered: true)
        let dates = reminder.nextDates(after: Self.date(11, 22, 9), count: 1, calendar: Self.calendar())
        #expect(dates == [Self.date(11, 22, 18, 30)])
    }

    @Test("Given Athens time, when four dates cross the end of summer time, then each stays at 10:00 local")
    func acrossDaylightSaving() {
        let athens = Self.calendar("Europe/Athens")
        let dates = WeeklyReminder.default.nextDates(after: Self.date(10, 14, 12, in: athens), count: 4, calendar: athens)
        #expect(dates == [17, 24, 31].map { Self.date(10, $0, 10, in: athens) } + [Self.date(11, 7, 10, in: athens)])
    }

    @Test("Given Sunday 02:00 at Lord Howe, when the clocks skip from 02:00 to 02:30, then that week's note is at 02:30")
    func acrossAHalfHourGap() {
        let lordHowe = Self.calendar("Australia/Lord_Howe")
        let reminder = WeeklyReminder(isEnabled: true, weekday: 1, hour: 2, minute: 0, wasOffered: true)
        let saturday = Date(timeIntervalSince1970: 1_758_931_200) // 2025-09-27T00:00:00Z, Saturday 10:30 there
        let dates = reminder.nextDates(after: saturday, count: 4, calendar: lordHowe)
        let local = dates.map { lordHowe.dateComponents([.month, .day, .hour, .minute], from: $0) }
        #expect(local.map { [$0.month, $0.day, $0.hour, $0.minute] } == [
            [9, 28, 2, 0], [10, 5, 2, 30], [10, 12, 2, 0], [10, 19, 2, 0]
        ])
    }

    @Test("Given Sunday 01:30 in New York, when asked between its two 01:30s, then the next is a week on")
    func insideARepeatedHour() {
        let newYork = Self.calendar("America/New_York")
        let reminder = WeeklyReminder(isEnabled: true, weekday: 1, hour: 1, minute: 30, wasOffered: true)
        let between = Date(timeIntervalSince1970: 1_762_063_200) // 2025-11-02T06:00:00Z, the second 01:00 there
        let dates = reminder.nextDates(after: between, count: 1, calendar: newYork)
        #expect(dates == [Date(timeIntervalSince1970: 1_762_669_800)]) // 2025-11-09T06:30:00Z, Sunday 01:30
    }

    @Test("Given out-of-range values, when creating, then they are clamped to a real day and time")
    func clamps() {
        let reminder = WeeklyReminder(isEnabled: true, weekday: 9, hour: 25, minute: -3, wasOffered: false)
        #expect(reminder.weekday == 7)
        #expect(reminder.hour == 23)
        #expect(reminder.minute == 0)
    }
}

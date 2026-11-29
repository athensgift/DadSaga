import Foundation

/// The dad's choice about the one weekly notification with the quest of the week (ADR-0024).
public struct WeeklyReminder: Hashable, Sendable {
    /// Off until the dad says yes.
    public var isEnabled: Bool
    /// 1 = Sunday … 7 = Saturday, as `Calendar` counts weekdays.
    public var weekday: Int { didSet { weekday = min(max(weekday, 1), 7) } }
    public var hour: Int { didSet { hour = min(max(hour, 0), 23) } }
    public var minute: Int { didSet { minute = min(max(minute, 0), 59) } }
    /// Whether the dad already answered the offer on home, either way. It is never shown twice.
    public var wasOffered: Bool

    /// Saturday 10:00, off, not offered yet.
    public static let `default` = WeeklyReminder(isEnabled: false, weekday: 7, hour: 10, minute: 0, wasOffered: false)

    public init(isEnabled: Bool, weekday: Int, hour: Int, minute: Int, wasOffered: Bool) {
        self.isEnabled = isEnabled
        self.weekday = min(max(weekday, 1), 7)
        self.hour = min(max(hour, 0), 23)
        self.minute = min(max(minute, 0), 59)
        self.wasOffered = wasOffered
    }

    /// The next `count` times it is due, strictly after `date`, one a week, in the calendar's time zone.
    ///
    /// Each is found anew on its own day, seven calendar days after the last, never 7 × 24 hours on: the first moment
    /// that day the clock reads `hour:minute`, or, when the clocks skip that time, the moment they jump. Only the
    /// calendar's time zone is read: its first weekday and its calendar system change no date. Worked out here rather
    /// than by `Calendar.nextDate`, whose `.nextTime` skips a whole week at a half-hour change (Lord Howe).
    public func nextDates(after date: Date, count: Int, calendar: Calendar) -> [Date] {
        guard count > 0 else { return [] }
        let zone = calendar.timeZone
        let today = CalendarDay(date, in: zone)
        var first = today.adding(days: (weekday - Self.weekday(of: today) + 7) % 7)
        if due(on: first, in: zone) <= date { first = first.adding(days: 7) }
        return (0..<count).map { due(on: first.adding(days: 7 * $0), in: zone) }
    }

    /// 1 = Sunday … 7 = Saturday.
    private static func weekday(of day: CalendarDay) -> Int {
        var gregorian = Calendar(identifier: .gregorian)
        gregorian.timeZone = .gmt
        return gregorian.component(.weekday, from: day.start(in: .gmt))
    }

    /// The first moment on `day` the clock reads `hour:minute`; in a time the clocks skip, the moment they jump.
    private func due(on day: CalendarDay, in zone: TimeZone) -> Date {
        let wallClock = day.start(in: .gmt).addingTimeInterval(TimeInterval(hour * 3600 + minute * 60))
        let offsets = Set([-86_400.0, 0, 86_400].map { zone.secondsFromGMT(for: wallClock.addingTimeInterval($0)) })
        let readings = offsets.map { wallClock.addingTimeInterval(-TimeInterval($0)) }
            .filter { zone.secondsFromGMT(for: $0) == Int(wallClock.timeIntervalSince($0)) }
        if let earliest = readings.min() { return earliest }
        // Skipped: the clocks jump somewhere between the time read with the later offset and with the earlier one.
        var before = wallClock.addingTimeInterval(-TimeInterval(offsets.max() ?? 0))
        var after = wallClock.addingTimeInterval(-TimeInterval(offsets.min() ?? 0))
        let offsetBefore = zone.secondsFromGMT(for: before)
        while after.timeIntervalSince(before) > 1 {
            let middle = before.addingTimeInterval((after.timeIntervalSince(before) / 2).rounded(.down))
            if zone.secondsFromGMT(for: middle) == offsetBefore { before = middle } else { after = middle }
        }
        return after
    }
}

import Domain
import Foundation

/// The days a quest or a boss can be dated (a first has its own page and window): from the child's birth day (any day
/// for a card of before the birth) to today, and the label of the row that picks one.
public struct EntryDateWindow: Equatable, Sendable {
    public let label: String
    public let earliest: Date
    public let latest: Date

    public var range: ClosedRange<Date> { earliest...latest }

    /// The days an entry of this child can be dated, today (`now`) the last: from the birth day for a card of after the
    /// birth, any day for one of before it (`UnlockRules`). An entry already dated (`current`) keeps its own day in
    /// the window, so correcting its note never has to move it.
    init(label: String, beforeBirth: Bool, child: Child?, current: Date? = nil, now: Date, timeZone: TimeZone) {
        let birthDay = child.flatMap {
            UnlockRules.earliestDay(beforeBirth: beforeBirth, child: $0, today: CalendarDay(now, in: timeZone))
        }
        self.label = label
        earliest = min(birthDay?.start(in: timeZone) ?? .distantPast, current ?? .distantFuture)
        latest = max(now, current ?? .distantPast)
    }
}

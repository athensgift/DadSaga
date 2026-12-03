import Foundation

/// When a photo was taken, as an instant: its wall clock on that day in the device's zone (ADR-0101 §4). The offset
/// some cameras add is ignored: the day the photo was taken is the day where it was taken, the one the dad remembers.
public protocol GetPhotoTakenDateUseCase: Sendable {
    /// `nil` when the photo says no time, or one that doesn't exist.
    func execute(imageData: Data) async -> Date?
}

public struct DefaultGetPhotoTakenDateUseCase: GetPhotoTakenDateUseCase {
    private let reader: any PhotoTakenTimeReader
    private let timeZone: TimeZone

    public init(reader: any PhotoTakenTimeReader, timeZone: TimeZone = .autoupdatingCurrent) {
        self.reader = reader
        self.timeZone = timeZone
    }

    public func execute(imageData: Data) async -> Date? {
        guard let time = await reader.takenTime(of: imageData) else { return nil }
        return Self.date(of: time, in: timeZone)
    }

    /// The wall clock on the Gregorian calendar in `timeZone`. A day that doesn't exist (30 February, month 13, the
    /// zeros a camera with no clock writes) gives `nil`; so does a time a clock change skipped, unless it still lands
    /// on the same day.
    static func date(of time: DateComponents, in timeZone: TimeZone) -> Date? {
        guard let year = time.year, let month = time.month, let day = time.day,
              let hour = time.hour, let minute = time.minute else { return nil }
        let second = time.second ?? 0
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        guard year >= 1, (1...12).contains(month), (0...23).contains(hour), (0...59).contains(minute),
              (0...60).contains(second),
              let range = calendar.range(of: .day, in: .month, for: calendar.date(from: DateComponents(
                  year: year, month: month, day: 1, hour: 12
              )) ?? .distantPast),
              range.contains(day)
        else { return nil }
        let wanted = DateComponents(year: year, month: month, day: day, hour: hour, minute: minute, second: second)
        guard let date = calendar.date(from: wanted) else { return nil }
        let landed = calendar.dateComponents([.year, .month, .day], from: date)
        guard landed.year == year, landed.month == month, landed.day == day else { return nil }
        return date
    }
}

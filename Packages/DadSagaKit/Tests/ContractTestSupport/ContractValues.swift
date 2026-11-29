import Foundation

/// How the rule goldens write a value that JSON has no type for (`contract/README.md`, "How each side compares").
/// Foundation only, so a test target writes its own entities' values with these.
public enum ContractValues {
    /// A day as `yyyy-MM-dd`. A year below 0 is a minus and four digits (`-0001-12-15`), as `java.time` writes it.
    /// Years past 9999 aren't in the format (`java.time` writes a plus).
    public static func dayText(year: Int, month: Int, day: Int) -> String {
        let digits = String(format: "%04d-%02d-%02d", abs(year), month, day)
        return year < 0 ? "-" + digits : digits
    }

    /// The year, month and day of a `dayText`, in that order.
    public static func dayParts(_ text: String) throws -> [Int] {
        let negative = text.hasPrefix("-")
        let parts = (negative ? String(text.dropFirst()) : text).split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { throw ContractValueError(text: text) }
        return [negative ? -parts[0] : parts[0], parts[1], parts[2]]
    }

    /// An instant as ISO 8601 in UTC with whole seconds: `2025-09-07T04:00:00Z`. Refuses a fraction of a second, which
    /// the format doesn't write.
    public static func instantText(_ date: Date) throws -> String {
        guard date.timeIntervalSince1970.rounded() == date.timeIntervalSince1970 else {
            throw ContractValueError(text: "\(date.timeIntervalSince1970)")
        }
        return date.formatted(.iso8601)
    }

    /// The instant of an `instantText`; one written otherwise throws, so a case is recorded as Kotlin writes it.
    public static func instant(_ text: String) throws -> Date {
        let date = try Date(text, strategy: .iso8601)
        guard try instantText(date) == text else { throw ContractValueError(text: text) }
        return date
    }
}

/// A contract value a test wrote wrong.
public struct ContractValueError: Error, Equatable {
    public let text: String

    public init(text: String) {
        self.text = text
    }
}

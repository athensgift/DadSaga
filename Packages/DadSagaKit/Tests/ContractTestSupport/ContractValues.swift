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

    /// An id as Swift writes it: uppercase. One written otherwise throws, so a golden holds ids only as `uuidString`
    /// gives them, the string `WeeklyQuest`'s hash and the timeline's tie-break read.
    public static func uuid(_ text: String) throws -> UUID {
        guard let id = UUID(uuidString: text), id.uuidString == text else { throw ContractValueError(text: text) }
        return id
    }

    /// A 64-bit hash as 16 lowercase hex digits, zero-padded: the bits of a `UInt64`.
    public static func hashText(_ value: UInt64) -> String {
        let digits = String(value, radix: 16)
        return String(repeating: "0", count: 16 - digits.count) + digits
    }

    /// A fraction as the 16 lowercase hex digits of its IEEE 754 bits, compared exactly; never a decimal, which Swift
    /// and Java write differently.
    public static func fractionText(_ value: Double) -> String {
        hashText(value.bitPattern)
    }

    /// A number as Swift's shortest decimal text, which reads back to the same bits: `-10.35`, `0.30000000000000004`.
    /// Only the hero art's geometry writes numbers so, for a reviewer to read an art change's diff (ADR-0093 §4); the
    /// rest of the contract writes fractions as hex (`fractionText`). Throws unless the number is finite and its text
    /// reads back to its bits.
    public static func decimalText(_ value: Double) throws -> String {
        let text = value.description
        guard value.isFinite, Double(text)?.bitPattern == value.bitPattern else {
            throw ContractValueError(text: text)
        }
        return text
    }

    /// An opaque sRGB colour as `#RRGGBB`, six uppercase hex digits, zero-padded. A value past `0xFFFFFF` throws.
    public static func colorText(_ rgb: UInt32) throws -> String {
        guard rgb <= 0xFFFFFF else { throw ContractValueError(text: String(rgb, radix: 16)) }
        return String(format: "#%06X", rgb)
    }

    /// A time zone a golden names by its IANA identifier.
    public static func zone(_ identifier: String) throws -> TimeZone {
        guard let zone = TimeZone(identifier: identifier) else { throw ContractValueError(text: identifier) }
        return zone
    }

    /// The calendar systems a golden names, as a phone may be set to them.
    public static let calendarNames: [String: Calendar.Identifier] = [
        "gregorian": .gregorian, "iso8601": .iso8601, "buddhist": .buddhist, "japanese": .japanese,
        "persian": .persian, "hebrew": .hebrew, "islamicUmmAlQura": .islamicUmmAlQura, "islamicCivil": .islamicCivil,
        "chinese": .chinese, "indian": .indian, "coptic": .coptic, "ethiopicAmeteMihret": .ethiopicAmeteMihret,
        "republicOfChina": .republicOfChina
    ]

    /// A calendar as the app gets one: its time zone set, then its first weekday, last, since a locale could reset it.
    public static func calendar(_ name: String = "gregorian", zone: String, firstWeekday: Int) throws -> Calendar {
        guard let identifier = calendarNames[name] else { throw ContractValueError(text: name) }
        var calendar = Calendar(identifier: identifier)
        calendar.timeZone = try self.zone(zone)
        calendar.firstWeekday = firstWeekday
        return calendar
    }
}

/// A contract value a test wrote wrong.
public struct ContractValueError: Error, Equatable {
    public let text: String

    public init(text: String) {
        self.text = text
    }
}

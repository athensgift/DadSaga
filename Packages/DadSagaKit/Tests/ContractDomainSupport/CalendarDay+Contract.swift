import ContractTestSupport
import Domain
import Foundation

extension CalendarDay {
    /// The day a golden writes as `yyyy-MM-dd`; a day the calendar doesn't have, or one written otherwise, throws.
    public init(contract text: String) throws {
        let parts = try ContractValues.dayParts(text)
        guard let day = CalendarDay(year: parts[0], month: parts[1], day: parts[2]), day.contractText == text else {
            throw ContractValueError(text: text)
        }
        self = day
    }

    /// The day as a golden writes it.
    public var contractText: String { ContractValues.dayText(year: year, month: month, day: day) }
}

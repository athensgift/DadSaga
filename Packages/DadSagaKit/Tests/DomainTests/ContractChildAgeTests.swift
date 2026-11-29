import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/child-age.json`: `Child.age(on:)` and `Child.day(atMonths:)`, the one age rule (ADR-0048 §2,
/// ADR-0053 §1). A missing `birthDay` is a child not born yet; a missing `ageMonths` is before the birth.
struct ChildAgeContract: Codable, Equatable {
    struct Age: Codable, Equatable {
        let birthDay: String?
        let day: String
        let ageMonths: Int?
    }

    struct DayAtMonths: Codable, Equatable {
        let birthDay: String?
        let atMonths: Int
        let day: String?
    }

    let ages: [Age]
    let dayAtMonths: [DayAtMonths]

    static func recorded() throws -> ChildAgeContract {
        try ChildAgeContract(
            ages: ageCases.map { birth, day in
                let child = Child(name: "", birthDay: try birth.map(CalendarDay.init(contract:)))
                return Age(birthDay: birth, day: day, ageMonths: child.age(on: try CalendarDay(contract: day)).months)
            },
            dayAtMonths: dayAtMonthsCases.map { birth, months in
                let child = Child(name: "", birthDay: try birth.map(CalendarDay.init(contract:)))
                return DayAtMonths(birthDay: birth, atMonths: months, day: child.day(atMonths: months)?.contractText)
            }
        )
    }

    /// The day before, of and after the birth; 31 January and 29 February births; a century; a clamped day.
    private static let ageCases: [(String?, String)] = [
        (nil, "2026-03-15"), ("2026-03-15", "2026-03-14"), ("2026-03-15", "2026-03-15"), ("2026-03-15", "2026-04-14"),
        ("2026-03-15", "2026-04-15"), ("2026-03-15", "2026-05-15"), ("2024-01-31", "2024-02-28"),
        ("2024-01-31", "2024-02-29"), ("2024-01-31", "2024-03-30"), ("2024-01-31", "2024-03-31"),
        ("2024-01-31", "2025-02-28"), ("2024-02-29", "2025-02-28"), ("2024-02-29", "2025-03-01"),
        ("2024-02-29", "2028-02-28"), ("2024-02-29", "2028-02-29"), ("2000-02-29", "2100-02-28"),
        ("2025-12-31", "2026-01-01"), ("2019-08-31", "2026-02-27"), ("2019-08-31", "2026-02-28"),
        ("2026-03-15", "2020-01-01")
    ]

    private static let dayAtMonthsCases: [(String?, Int)] = [
        (nil, 0), ("2024-01-31", 0), ("2024-01-31", 1), ("2024-01-31", 2), ("2024-01-31", 12), ("2024-01-31", 13),
        ("2024-01-31", 49), ("2024-02-29", 12), ("2024-02-29", 48), ("2025-03-31", 1), ("2025-03-31", 6)
    ]
}

/// Android's suite of the same name replays it. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract child age", .serialized)
struct ContractChildAgeTests {
    /// The one test that writes `contract/rules/child-age.json`.
    @Test("Given the child age cases, when answering them, then it is what contract/rules/child-age.json records")
    func recordedAges() throws {
        try Contract.check(try ChildAgeContract.recorded(), at: "rules/child-age.json")
    }

    @Test("Given the age cases, when reading them, then one is before the birth, one on it and one a clamped month")
    func traps() throws {
        let record = try ChildAgeContract.recorded()
        #expect(record.ages.contains { $0.birthDay != nil && $0.ageMonths == nil })
        #expect(record.ages.contains { $0.birthDay == nil && $0.ageMonths == nil })
        #expect(record.ages.contains { $0.birthDay == $0.day && $0.ageMonths == 0 })
        #expect(record.ages.contains { $0.birthDay == "2024-01-31" && $0.day == "2024-02-29" && $0.ageMonths == 1 })
        #expect(record.dayAtMonths.contains { $0.birthDay == nil && $0.day == nil })
    }
}

import ContractCatalogSupport
import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/unlock-rules.json`: `UnlockRules` on the fixture catalog (ADR-0084 §3), and on two valid cases laid
/// over it. Recorded here, not in DomainTests, because the fixture catalog loads through Data. A missing `ageMonths` is
/// before the birth; ids are listed in the rule's order.
struct UnlockRulesContract: Codable, Equatable {
    struct Family: Codable, Equatable {
        let hasPartner: Bool
        let hasOlderSibling: Bool
        let hasYoungerSibling: Bool
    }

    struct Ages: Codable, Equatable {
        let overlay: String?
        let ageMonths: Int?
        let reachedWorlds: [String]
        let currentWorld: String?
        let isBeyondContent: Bool
        let aheadWorlds: [String]
        let firsts: [String]
    }

    struct WorldView: Codable, Equatable {
        let worldID: String
        let quests: [String]
        let bosses: [String]
    }

    struct View: Codable, Equatable {
        let ageMonths: Int?
        let family: Family
        let worlds: [WorldView]
    }

    struct Offered: Codable, Equatable {
        let ageMonths: Int?
        let family: Family
        let quests: [String]
        let bosses: [String]
    }

    struct Dating: Codable, Equatable {
        let day: String
        let current: String?
        let canDate: Bool
    }

    struct FirstDays: Codable, Equatable {
        let firstID: String
        let birthDay: String?
        let today: String
        let earliestDay: String?
        let dates: [Dating]
    }

    let ages: [Ages]
    let views: [View]
    let offered: [Offered]
    let firstDays: [FirstDays]

    static func recorded() async throws -> UnlockRulesContract {
        let catalog = try await ContractCatalog.load()
        var ages = try agesSection(catalog, overlay: nil, ages: [nil] + Array(0...12))
        let overlays: [(String, [Int?])] = [
            ("valid/open-ended-last-world", [nil, 5, 11, 12, 40]), ("valid/no-world-before-birth", [nil, 0, 12])
        ]
        for (overlay, months) in overlays {
            ages += try agesSection(try await ContractCatalog.load(overlay: overlay), overlay: overlay, ages: months)
        }
        return try UnlockRulesContract(
            ages: ages,
            views: viewPairs.map { months, family in
                let age = age(months)
                let facts = facts(family)
                return View(ageMonths: months, family: family, worlds: catalog.worlds.map { world in
                    WorldView(
                        worldID: world.id,
                        quests: UnlockRules.quests(for: world, in: catalog, age: age, family: facts).map(\.id),
                        bosses: UnlockRules.bosses(for: world, in: catalog, age: age, family: facts).map(\.id)
                    )
                })
            },
            offered: offeredPairs.map { months, family in
                let age = age(months)
                let facts = facts(family)
                return Offered(
                    ageMonths: months,
                    family: family,
                    quests: catalog.quests.filter { UnlockRules.isOffered($0, in: catalog, age: age, family: facts) }.map(\.id),
                    bosses: catalog.bosses.filter { UnlockRules.isOffered($0, in: catalog, age: age, family: facts) }.map(\.id)
                )
            },
            firstDays: try firstDayCases.map { try firstDays($0, catalog: catalog) }
        )
    }

    /// Every family: the three facts in every mix, everyone first.
    static let families: [Family] = [true, false].flatMap { partner in
        [true, false].flatMap { older in
            [true, false].map { Family(hasPartner: partner, hasOlderSibling: older, hasYoungerSibling: $0) }
        }
    }

    /// Every age with everyone; the other families before the birth and either side of the worlds' boundary.
    private static let viewPairs: [(Int?, Family)] = ([nil] + Array(0...12)).map { ($0, families[0]) }
        + families.dropFirst().flatMap { family in [nil, 5, 7].map { ($0, family) } }

    /// Each world's ages, past the content, with everyone and with no one.
    private static let offeredPairs: [(Int?, Family)] = [families[0], families[families.count - 1]].flatMap { family in
        [nil, 0, 2, 5, 7, 11, 12].map { ($0, family) }
    }

    private static func agesSection(_ catalog: ContentCatalog, overlay: String?, ages: [Int?]) throws -> [Ages] {
        ages.map { months in
            let age = age(months)
            return Ages(
                overlay: overlay,
                ageMonths: months,
                reachedWorlds: UnlockRules.reachedWorlds(in: catalog, age: age).map(\.id),
                currentWorld: UnlockRules.currentWorld(in: catalog, age: age)?.id,
                isBeyondContent: UnlockRules.isBeyondContent(catalog, age: age),
                aheadWorlds: catalog.worlds.filter { UnlockRules.isAhead($0, at: age) }.map(\.id),
                firsts: UnlockRules.firsts(in: catalog, age: age).map(\.id)
            )
        }
    }

    private struct FirstDayCase {
        let firstID: String
        let birthDay: String?
        let today: String
        let dates: [(day: String, current: String?)]
    }

    /// A first before birth; one after it, with and without a day already dated earlier; a child not born yet, or born
    /// after today; a retired first.
    private static let firstDayCases = [
        FirstDayCase(firstID: "f-news", birthDay: "2025-08-25", today: "2025-11-25",
                     dates: [("2020-01-01", nil), ("2025-11-25", nil)]),
        FirstDayCase(firstID: "f-smile", birthDay: "2025-08-25", today: "2025-11-25", dates: [
            ("2025-08-25", nil), ("2025-08-24", nil), ("2025-08-15", "2025-08-15"), ("2025-08-18", "2025-08-15"),
            ("2025-08-14", "2025-08-15"), ("2025-08-25", "2025-09-01"), ("2025-08-24", "2025-09-01")
        ]),
        FirstDayCase(firstID: "f-smile", birthDay: nil, today: "2025-11-25",
                     dates: [("2025-11-25", nil), ("2025-11-24", nil)]),
        FirstDayCase(firstID: "f-smile", birthDay: "2025-11-26", today: "2025-11-25",
                     dates: [("2025-11-25", nil), ("2025-11-24", nil)]),
        FirstDayCase(firstID: "f-old", birthDay: "2025-08-25", today: "2025-11-25",
                     dates: [("2025-08-25", nil), ("2025-08-24", nil)])
    ]

    private static func firstDays(_ item: FirstDayCase, catalog: ContentCatalog) throws -> FirstDays {
        guard let first = catalog.first(id: item.firstID) else { throw ContractValueError(text: item.firstID) }
        let child = Child(name: "", birthDay: try item.birthDay.map(CalendarDay.init(contract:)))
        let today = try CalendarDay(contract: item.today)
        return FirstDays(
            firstID: item.firstID,
            birthDay: item.birthDay,
            today: item.today,
            earliestDay: UnlockRules.earliestDay(for: first, child: child, today: today)?.contractText,
            dates: try item.dates.map { day, current in
                Dating(day: day, current: current, canDate: UnlockRules.canDate(
                    first, on: try CalendarDay(contract: day), child: child, today: today,
                    current: try current.map(CalendarDay.init(contract:))
                ))
            }
        )
    }

    private static func age(_ months: Int?) -> ChildAge {
        months.map(ChildAge.months) ?? .beforeBirth
    }

    private static func facts(_ family: Family) -> FamilyFacts {
        FamilyFacts(
            hasPartner: family.hasPartner,
            hasOlderSibling: family.hasOlderSibling,
            hasYoungerSibling: family.hasYoungerSibling
        )
    }
}

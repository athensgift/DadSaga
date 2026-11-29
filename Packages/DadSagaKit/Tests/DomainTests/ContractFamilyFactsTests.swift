import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/family-facts.json`: `FamilyFacts(profile:child:)`, who a card is for (ADR-0053 §4). Each family's
/// facts are asked for each child, then for each removed child, in order.
struct FamilyFactsContract: Codable, Equatable {
    struct Member: Codable, Equatable {
        let id: String
        let birthDay: String?
    }

    struct Facts: Codable, Equatable {
        let childID: String
        let hasPartner: Bool
        let hasOlderSibling: Bool
        let hasYoungerSibling: Bool
    }

    struct Family: Codable, Equatable {
        let hasPartner: Bool
        let children: [Member]
        let removedChildren: [Member]
        let facts: [Facts]
    }

    let families: [Family]

    static func recorded() throws -> FamilyFactsContract {
        try FamilyFactsContract(families: familyCases.map { hasPartner, children, removed in
            let profile = PlayerProfile(
                id: try uuid(0),
                children: try children.map(child),
                heroClassID: "h",
                hasPartner: hasPartner,
                removedChildren: try removed.map(child)
            )
            return Family(
                hasPartner: hasPartner,
                children: profile.children.map(member),
                removedChildren: profile.removedChildren.map(member),
                facts: (profile.children + profile.removedChildren).map { child in
                    let facts = FamilyFacts(profile: profile, child: child)
                    return Facts(
                        childID: child.id.uuidString,
                        hasPartner: facts.hasPartner,
                        hasOlderSibling: facts.hasOlderSibling,
                        hasYoungerSibling: facts.hasYoungerSibling
                    )
                }
            )
        })
    }

    /// A child as a case writes it: a number for its id, and its birth day or `nil` while on the way.
    private typealias Case = (number: Int, birthDay: String?)

    // swiftlint:disable large_tuple
    /// An only child, born or on the way; listed younger first; twins; a child on the way beside born ones; a removed
    /// child who no longer counts, asked about itself too; no partner.
    private static let familyCases: [(Bool, [Case], [Case])] = [
        (true, [(1, "2025-05-01")], []),
        (false, [(1, nil)], []),
        (true, [(2, "2025-05-01"), (1, "2022-02-10")], []),
        (true, [(1, "2025-05-01"), (2, "2025-05-01")], []),
        (true, [(1, "2025-05-01"), (2, nil)], []),
        (true, [(1, nil), (2, nil)], []),
        (true, [(1, "2023-07-07"), (2, "2023-07-07"), (3, "2025-01-20")], []),
        (true, [(1, "2021-03-03"), (2, "2023-09-09"), (3, nil)], []),
        (true, [(2, "2025-05-01")], [(1, "2022-02-10")]),
        (true, [(2, nil)], [(1, "2022-02-10")]),
        (false, [(1, "2022-02-10"), (2, "2025-05-01")], [])
    ]
    // swiftlint:enable large_tuple

    private static func child(_ item: Case) throws -> Child {
        Child(id: try uuid(item.number), name: "", birthDay: try item.birthDay.map(CalendarDay.init(contract:)))
    }

    private static func member(_ child: Child) -> Member {
        Member(id: child.id.uuidString, birthDay: child.birthDay?.contractText)
    }

    /// A fixed id; uppercase, as `uuidString` writes it.
    private static func uuid(_ number: Int) throws -> UUID {
        guard let id = UUID(uuidString: String(format: "00000000-0000-4000-8000-%012X", number + 0xA0)) else {
            throw ContractValueError(text: "\(number)")
        }
        return id
    }
}

/// Android's suite of the same name replays it. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract family facts", .serialized)
struct ContractFamilyFactsTests {
    /// The one test that writes `contract/rules/family-facts.json`.
    @Test("Given the families, when finding each child's facts, then it is what contract/rules/family-facts.json records")
    func recordedFacts() throws {
        try Contract.check(try FamilyFactsContract.recorded(), at: "rules/family-facts.json")
    }

    @Test("Given the families, when reading them, then twins, a child on the way and a removed child are there")
    func families() throws {
        let families = try FamilyFactsContract.recorded().families
        #expect(families.contains { family in
            Set(family.children.compactMap(\.birthDay)).count < family.children.compactMap(\.birthDay).count
        })
        #expect(families.contains { $0.children.contains { $0.birthDay == nil } && $0.children.count > 1 })
        #expect(families.contains { !$0.removedChildren.isEmpty })
    }

    @Test("Given the facts, when reading them, then each fact is both true and false somewhere")
    func everyFactBothWays() throws {
        let facts = try FamilyFactsContract.recorded().families.flatMap(\.facts)
        for fact in [\FamilyFactsContract.Facts.hasPartner, \.hasOlderSibling, \.hasYoungerSibling] {
            #expect(facts.contains { $0[keyPath: fact] } && facts.contains { !$0[keyPath: fact] })
        }
    }
}

import ContractCatalogSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/gear-rules.json`, replayed by Android's suite of the same name. The other tests are the record's own
/// checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract gear rules", .serialized)
struct ContractGearRulesTests {
    /// The one test that writes `contract/rules/gear-rules.json`.
    @Test("Given gear and outfits, when ordering and wearing it, then it is what contract/rules/gear-rules.json records")
    func recordedGear() async throws {
        try Contract.check(try await GearRulesContract.recorded(), at: "rules/gear-rules.json")
    }

    @Test("Given every order of the catalog's five items, when ordering them, then the order is the same")
    func everyPermutationOrdersTheSame() async throws {
        let catalog = try await ContractCatalog.load()
        let expected = GearRules.ordered(catalog.gear, in: catalog)
        for permutation in permutations(catalog.gear) {
            #expect(GearRules.ordered(permutation, in: catalog) == expected)
        }
    }

    @Test("Given no titles, when ordering gear, then each slot keeps the order given")
    func noTitlesKeepTheInput() async throws {
        let record = try await GearRulesContract.recorded()
        let bare = try await ContractCatalog.load(overlay: DadStandingContract.noTitles)
        for item in record.ordered where item.overlay != nil {
            let items = try GearRulesContract.items(item.itemIDs, catalog: bare)
            let bySlot = Skill.allCases.flatMap { skill in items.filter { $0.skill == skill } }.map(\.id)
            #expect(item.orderedIDs == bySlot)
        }
    }

    @Test("Given every outfit, when wearing it, then at most one earned item per slot is worn")
    func oneEarnedItemPerSlot() async throws {
        let catalog = try await ContractCatalog.load()
        for item in try await GearRulesContract.recorded().equipped {
            let worn = try GearRulesContract.items(item.equippedIDs, catalog: catalog)
            #expect(Set(worn.map(\.skill)).count == worn.count)
            #expect(Set(item.equippedIDs).isSubset(of: item.earnedIDs))
        }
    }

    @Test("Given an item chosen by its former id that isn't its slot's best, when wearing it, then it is the one worn")
    func formerIDChoiceIsWorn() async throws {
        let given = try await GearRulesContract.recorded().given
        let automatic = try #require(given.first { $0.outfit.isEmpty })
        let byFormerID = try #require(given.first { $0.outfit["care"]?.id == "rag" })
        #expect(automatic.equippedIDs.first == "mug")
        #expect(byFormerID.equippedIDs.first == "cloth")
    }

    private func permutations(_ items: [GearItem]) -> [[GearItem]] {
        guard let first = items.first else { return [[]] }
        return permutations(Array(items.dropFirst())).flatMap { rest in
            (0...rest.count).map { index in
                var permutation = rest
                permutation.insert(first, at: index)
                return permutation
            }
        }
    }
}

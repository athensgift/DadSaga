import ContractCatalogSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/unlock-rules.json`, replayed by Android's suite of the same name. The other tests are the record's
/// own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract unlock rules", .serialized)
struct ContractUnlockRulesTests {
    /// The one test that writes `contract/rules/unlock-rules.json`.
    @Test("Given the fixture catalog, when asking what is on offer, then it is what contract/rules/unlock-rules.json records")
    func recordedRules() async throws {
        try Contract.check(try await UnlockRulesContract.recorded(), at: "rules/unlock-rules.json")
    }

    /// A card of the world before birth for every family is on offer at every age: the one kind never left out.
    @Test("Given the record, when reading the cards on offer, then each is offered somewhere, and most not somewhere else")
    func everyCardBothWays() async throws {
        let catalog = try await ContractCatalog.load()
        let offered = try await UnlockRulesContract.recorded().offered
        let always = { (worldID: String, onlyFor: Set<Audience>) in
            onlyFor.isEmpty && catalog.world(id: worldID)?.isBeforeBirth == true
        }
        for quest in catalog.quests where !quest.isRetired {
            #expect(offered.contains { $0.quests.contains(quest.id) }, "\(quest.id)")
            #expect(offered.contains { !$0.quests.contains(quest.id) } != always(quest.worldID, quest.onlyFor), "\(quest.id)")
        }
        for boss in catalog.bosses {
            #expect(offered.contains { $0.bosses.contains(boss.id) }, "\(boss.id)")
            #expect(offered.contains { !$0.bosses.contains(boss.id) } != always(boss.worldID, boss.onlyFor), "\(boss.id)")
        }
    }

    @Test("Given the record, when reading it, then a retired quest is never on offer and a world ahead offers its cards")
    func retiredAndAhead() async throws {
        let catalog = try await ContractCatalog.load()
        let record = try await UnlockRulesContract.recorded()
        let retired = catalog.quests.filter(\.isRetired).map(\.id)
        #expect(!retired.isEmpty)
        let shown = record.views.flatMap(\.worlds).flatMap(\.quests) + record.offered.flatMap(\.quests)
        #expect(shown.allSatisfy { !retired.contains($0) })
        // Before the birth, the last world is ahead and still shows quests.
        #expect(record.views.contains { $0.ageMonths == nil && !($0.worlds.last?.quests.isEmpty ?? true) })
    }

    @Test("Given the record, when reading the ages, then both overlays are there and an age is past the content")
    func overlays() async throws {
        let ages = try await UnlockRulesContract.recorded().ages
        #expect(Set(ages.compactMap(\.overlay)) == ["valid/open-ended-last-world", "valid/no-world-before-birth"])
        #expect(ages.contains { $0.isBeyondContent } && ages.contains { !$0.isBeyondContent })
        #expect(ages.contains { $0.overlay == "valid/no-world-before-birth" && $0.ageMonths == nil && $0.isBeyondContent })
    }
}

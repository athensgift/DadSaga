import ContractCatalogSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/dad-standing.json`, replayed by Android's suite of the same name. The other tests are the record's
/// own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract dad standing", .serialized)
struct ContractDadStandingTests {
    /// The one test that writes `contract/rules/dad-standing.json`.
    @Test("Given cards, XP and kept titles, when finding the standing, then it is what contract/rules/dad-standing.json records")
    func recordedStanding() async throws {
        try Contract.check(try await DadStandingContract.recorded(), at: "rules/dad-standing.json")
    }

    @Test("Given the record, when reading it, then every title is held somewhere and each threshold is met alone")
    func everyTitleAndThreshold() async throws {
        let catalog = try await ContractCatalog.load()
        let record = try await DadStandingContract.recorded()
        #expect(Set(record.standings.compactMap(\.standing.titleID)) == Set(catalog.titles.map(\.id)))
        for title in catalog.titles where title.order > 0 {
            let onCatalog = record.reached.filter { $0.overlay == nil && $0.titleID != title.id }
            #expect(onCatalog.contains { $0.cardsDone == title.minCards - 1 && $0.xp >= title.minXP }, "\(title.id)")
            #expect(onCatalog.contains { $0.cardsDone >= title.minCards && $0.xp == title.minXP - 1 }, "\(title.id)")
        }
    }

    @Test("Given every standing with a known kept title, when keeping it and deleting one of his entries, then it stays as high")
    func deletionKeepsTheTitle() async throws {
        let catalog = try await ContractCatalog.load()
        // A kept title this version doesn't know (`t-newer`) is never replaced, so it keeps nothing it can show: a
        // deletion may lower the title shown here, while the newer version that kept it still shows its own.
        let known = { (id: String?) in id.map { catalog.title(id: $0) != nil } ?? true }
        for item in try await DadStandingContract.recorded().standings
        where item.overlay == nil && known(item.kept.titleID) {
            let events = try item.events.map { try $0.event() }
            let before = DadStanding(progress: DadStandingContract.progress(events, catalog: catalog), catalog: catalog,
                                     kept: item.kept.standing)
            let kept = item.kept.standing.keeping(titleID: before.titleToKeep?.id, catalog: catalog)
            for deleted in events where deleted.authorID == SagaCases.dad {
                let progress = DadStandingContract.progress(events.filter { $0.id != deleted.id }, catalog: catalog)
                let after = DadStanding(progress: progress, catalog: catalog, kept: kept)
                #expect((after.title?.order ?? -1) >= (before.title?.order ?? -1), "\(item.name)")
            }
        }
    }

    @Test("Given every standing, when leaving the partner's entries out, then nothing changes")
    func partnersEntriesChangeNothing() async throws {
        let catalog = try await ContractCatalog.load()
        for item in try await DadStandingContract.recorded().standings where item.overlay == nil {
            let own = try item.events.map { try $0.event() }.filter { $0.authorID == SagaCases.dad }
            let standing = DadStanding(progress: DadStandingContract.progress(own, catalog: catalog), catalog: catalog,
                                       kept: item.kept.standing)
            #expect(DadStandingContract.Standing(standing) == item.standing, "\(item.name)")
        }
    }

    @Test("Given unknown and former kept ids, when keeping, then t-newer stays and t-solid is never rewritten")
    func keptIDsStayAsWritten() async throws {
        let record = try await DadStandingContract.recorded()
        for item in record.keeping where item.kept.titleID == "t-newer" {
            #expect(item.result.titleID == "t-newer")
        }
        for item in record.keeping where item.kept.titleID == "t-solid" || item.other == "t-solid" {
            #expect([item.kept.titleID, item.other].contains(item.result.titleID))
        }
        #expect(record.keeping.contains { $0.result.titleID == "t-solid" })
        #expect(!record.standings.contains { $0.kept.titleID == "t-newer" && $0.standing.titleToKeepID != nil })
        #expect(record.keeping.allSatisfy { $0.kept.seenTitleID == $0.result.seenTitleID })
    }

    @Test("Given lists with equal orders, when finding the title, then one answer isn't the last of its list")
    func firstOfEqualOrders() async throws {
        let ties = try await DadStandingContract.recorded().orderTies
        var tied = 0
        for item in ties {
            let reached = item.titles.filter { $0.minCards <= item.cardsDone && $0.minXP <= item.xp }
            guard let top = reached.map(\.order).max() else { continue }
            let highest = reached.filter { $0.order == top }
            guard highest.count > 1 else { continue }
            tied += 1
            #expect(item.titleID == highest.first?.id)
        }
        #expect(tied >= 2)
        #expect(ties.contains { $0.titleID != nil && $0.titleID != $0.titles.last?.id })
        #expect(ties.contains { $0.titles.isEmpty && $0.titleID == nil })
    }
}

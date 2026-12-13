import ContractCatalogSupport
import ContractTestSupport
import Data
import Domain
import Foundation
import Testing

/// `contract/rules/screen-queries.json` and `contract/smoke/screen-queries.json`, replayed by Android's suite of the
/// same name. The other tests are the fixture record's own checklist. `.serialized`, as a suite that records
/// (ADR-0084 §3).
@Suite("Contract screen queries", .serialized)
struct ContractScreenQueriesTests {
    /// The one test that writes `contract/rules/screen-queries.json`.
    @Test("Given the fixture catalog, when reading home and the timeline, then each is what rules/screen-queries.json records")
    func recordedQueries() async throws {
        try Contract.check(try await fixtureRecord(), at: "rules/screen-queries.json")
    }

    /// The one test that writes `contract/smoke/screen-queries.json`. A card change records it again.
    @Test("Given the bundled content, when reading home and the timeline, then each is what smoke/screen-queries.json records")
    func recordedSmoke() async throws {
        let catalog = try await BundledContentRepository().fetchCatalog()
        try Contract.check(try await ScreenQueriesContract.recorded(on: catalog), at: "smoke/screen-queries.json")
    }

    @Test("Given child A at one instant, when reading home in Athens and in UTC, then the day and the current world differ")
    func zoneMovesTheDay() async throws {
        let homes = try family(try await fixtureRecord()).homes
        let athens = try #require(homes.first { $0.childID == nil && $0.zone == ScreenQueriesSagas.athens }?.overview)
        let utc = try #require(homes.first { $0.zone == ScreenQueriesSagas.utc }?.overview)
        #expect(athens.childID == ScreenQueriesSagas.childA.uuidString)
        #expect(utc.childID == athens.childID)
        #expect(athens.today != utc.today)
        #expect(athens.currentWorldID != nil && utc.currentWorldID != nil && athens.currentWorldID != utc.currentWorldID)
    }

    @Test("Given the record, when reading its homes, then each branch of the query is there")
    func everyBranch() async throws {
        let record = try await fixtureRecord()
        let homes = record.sagas.flatMap(\.homes)
        let overviews = homes.compactMap(\.overview)
        let childA = ScreenQueriesSagas.childA.uuidString
        #expect(homes.contains { $0.overview == nil })
        let family = try family(record).homes
        for asked in [nil, ScreenQueriesSagas.rowless.uuidString, ScreenQueriesSagas.removed.uuidString] {
            let home = try #require(family.first { $0.childID == asked }?.overview, "\(asked ?? "none")")
            #expect(home.childID == childA)
            #expect(home.shownWorldID == home.currentWorldID && home.isShowingCurrentWorld)
        }
        let removed = try #require(family.first { $0.childID == ScreenQueriesSagas.removed.uuidString })
        #expect(removed.worldID != removed.overview?.shownWorldID)
        let unknown = try #require(family.first { $0.worldID == ScreenQueriesSagas.unknownWorld }?.overview)
        #expect(unknown.shownWorldID == unknown.currentWorldID)
        #expect(overviews.contains { $0.isShowingWorldAhead })
        #expect(overviews.contains { $0.isBeyondContent && $0.shownWorldID == nil && $0.isShowingCurrentWorld })
        #expect(overviews.contains { $0.isBeyondContent && $0.shownWorldID != nil && !$0.isShowingCurrentWorld })
        #expect(overviews.contains { $0.ageMonths == nil })
        #expect(overviews.contains { !$0.situationalBossIDs.isEmpty })
        #expect(overviews.contains { $0.news != nil })
        #expect(overviews.contains { $0.equippedGearIDs.count < $0.gearIDs.count })
        #expect(overviews.contains { !$0.family.hasPartner } && overviews.contains { $0.family.hasPartner })
    }

    @Test("Given Ada left a world today, when reading home, then her film is offered until it is answered, and not in UTC")
    func filmOffer() async throws {
        let catalog = try await ContractCatalog.load()
        let left = try #require(catalog.worlds.first { !$0.isBeforeBirth })
        let homes = try family(try await fixtureRecord()).homes
        let offer = { (answered: [String], zone: String) throws in
            try #require(homes.first { $0.answered == answered.sorted() && $0.zone == zone }?.overview).sagaOffer
        }
        let offered = try #require(try offer([], ScreenQueriesSagas.athens))
        #expect(offered.childID == ScreenQueriesSagas.childA.uuidString)
        #expect(offered.worldID == left.id)
        #expect(try offer([], ScreenQueriesSagas.utc) == nil)
        let answers = ScreenQueriesSagas.answers(leaving: left)
        #expect(answers[0] == [offered.id])
        #expect(try offer(answers[0], ScreenQueriesSagas.athens) == nil)
        #expect(try offer(answers[1], ScreenQueriesSagas.athens) == offered)
        #expect(try offer(answers[2], ScreenQueriesSagas.athens) == offered)
        // Home about Ben still offers Ada's: the offer is the family's.
        let ben = try #require(homes.first { $0.childID == ScreenQueriesSagas.childB.uuidString }?.overview)
        #expect(ben.childID == ScreenQueriesSagas.childB.uuidString && ben.sagaOffer == offered)
    }

    @Test("Given the family saga, when listing its timeline, its children in order, the removed, rowless and unknown out")
    func timelineLeavesOut() async throws {
        let saga = try family(try await fixtureRecord())
        let events = try #require(saga.saga).events
        let listed = Set(saga.timeline.entryIDs)
        let left = events.filter { !listed.contains($0.id) }
        let leftOut = [ScreenQueriesSagas.removed.uuidString, ScreenQueriesSagas.rowless.uuidString]
        #expect(Set(left.map(\.id)) == Set(events.filter {
            leftOut.contains($0.childID) || $0.contentID == ScreenQueriesSagas.unknownQuest
        }.map(\.id)))
        #expect(left.count == 3)
        #expect(events.contains { listed.contains($0.id) && $0.authorID == SagaCases.partner.uuidString })
        #expect(saga.timeline.entryIDs.count == listed.count)
        #expect(saga.timeline.childIDs == [ScreenQueriesSagas.childA, ScreenQueriesSagas.childB, ScreenQueriesSagas.childC]
            .map(\.uuidString))
    }

    private func fixtureRecord() async throws -> ScreenQueriesContract {
        try await ScreenQueriesContract.recorded(on: try await ContractCatalog.load())
    }

    private func family(_ record: ScreenQueriesContract) throws -> ScreenQueriesContract.SagaCase {
        try #require(record.sagas.first { $0.name == "family" })
    }
}

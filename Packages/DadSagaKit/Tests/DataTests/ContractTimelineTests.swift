import ContractCatalogSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/timeline.json`, replayed by Android's suite of the same name. The other tests are the record's own
/// checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract timeline", .serialized)
struct ContractTimelineTests {
    /// The one test that writes `contract/rules/timeline.json`.
    @Test("Given the sagas, when listing their timelines, then each is what contract/rules/timeline.json records")
    func recordedTimeline() async throws {
        try Contract.check(try await TimelineContract.recorded(), at: "rules/timeline.json")
    }

    @Test("Given the tied and seeded sagas, when reading them, then a pair at one instant orders apart as signed halves")
    func tiesThatJavaWouldOrderOtherwise() async throws {
        let sagas = try await TimelineContract.recorded().sagas
        for name in ["ties", "seeded"] {
            let entries = try #require(sagas.first { $0.name == name }).entries
            let pairs = entries.indices.dropLast().map { (entries[$0], entries[$0 + 1]) }
            #expect(pairs.contains { lhs, rhs in
                lhs.date == rhs.date && SagaCases.ordersDiffer(SagaCases.id(lhs.id), SagaCases.id(rhs.id))
            }, "\(name)")
        }
    }

    @Test("Given renamed, retired and unknown cards, when listing them, then each is under its current id or left out")
    func currentIDsOnly() async throws {
        let catalog = try await ContractCatalog.load()
        let saga = try #require(try await TimelineContract.recorded().sagas.first { $0.name == "renamedRetiredUnknown" })
        let listed = saga.entries.map(\.contentID)
        #expect(Set(listed) == ["q-w1-old", "q-w2-wait", "b-w1-crew", "f-roll", "f-old"])
        #expect(listed.filter { $0 == "q-w1-old" }.count == 3)
        #expect(saga.events.count - saga.entries.count == 4)
        #expect(catalog.first(id: "f-old")?.isRetired == true)
    }
}

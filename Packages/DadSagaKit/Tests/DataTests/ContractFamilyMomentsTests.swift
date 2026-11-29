import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/family-moments.json`, replayed by Android's suite of the same name. The other tests are the record's
/// own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract family moments", .serialized)
struct ContractFamilyMomentsTests {
    /// The one test that writes `contract/rules/family-moments.json`.
    @Test("Given the sagas, when finding each child's moments, then they are what contract/rules/family-moments.json records")
    func recordedMoments() async throws {
        try Contract.check(try await FamilyMomentsContract.recorded(), at: "rules/family-moments.json")
    }

    @Test("Given both parents capturing one first at one instant, in either order, then the moment is the lower id's")
    func bothParentsOneInstant() async throws {
        let sagas = try await FamilyMomentsContract.recorded().sagas
        for name in ["bothParentsOneInstant", "bothParentsOneInstantReversed"] {
            let saga = try #require(sagas.first { $0.name == name })
            let moments = try #require(saga.children.first).moments
            #expect(moments.map(\.eventID) == ["0A000000-0000-4000-8000-0000000000F2"], "\(name)")
        }
    }

    @Test("Given a first captured twice, when reading the moments, then it is one moment, the earlier, under its current id")
    func onceAndEarlier() async throws {
        let sagas = try await FamilyMomentsContract.recorded().sagas
        let twice = try #require(sagas.first { $0.name == "oneParentTwice" }?.children.first).moments
        #expect(twice.map(\.eventID) == ["00000000-0000-4000-8000-0000000005A1"])
        let former = try #require(sagas.first { $0.name == "formerIDFirst" }?.children.first)
        #expect(former.moments.filter { $0.firstID == "f-roll" }.map(\.eventID) == ["00000000-0000-4000-8000-0000000005C1"])
        #expect(former.capturedFirstIDs == ["f-news", "f-roll"])
        #expect(sagas.allSatisfy { $0.children.last?.moments.isEmpty == true })
    }

    /// Swift's sort is stable, and the timeline's oldest-first order breaks the tie by `uuidString`: `10…` before
    /// `80…`, which Java's signed halves would swap.
    @Test("Given two firsts of one child at one instant, when reading the moments, then they keep ascending id")
    func tieKeepsAscendingID() async throws {
        let sagas = try await FamilyMomentsContract.recorded().sagas
        let moments = try #require(sagas.first { $0.name == "twoFirstsOneInstant" }?.children.first).moments
        #expect(moments.map(\.eventID) == [
            "10000000-0000-4000-8000-0000000005B2", "80000000-0000-4000-8000-0000000005B1"
        ])
        let notes = try #require(sagas.first { $0.name == "notesAndPhotos" }?.children.first).moments
        #expect(Set(notes.map(\.note)) == [nil, "", "Πρώτη βόλτα στη θάλασσα 🌊", "Line one\nLine two"])
        #expect(notes.contains { $0.photoIDs.count == 5 })
    }
}

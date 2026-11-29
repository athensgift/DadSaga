import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/saga-copy-rules.json`, replayed by Android's suite of the same name. The other tests are the
/// record's own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract saga copy rules", .serialized)
struct ContractSagaCopyRulesTests {
    /// The one test that writes `contract/rules/saga-copy-rules.json`.
    @Test("Given the copy cases, when checking each saga and replacing photos, then it is what saga-copy-rules.json records")
    func recordedRules() throws {
        try Contract.check(try SagaCopyRulesContract.recorded(), at: "rules/saga-copy-rules.json")
    }

    private static let order = ["noChild", "duplicateChild", "emptyChildName", "duplicateEntry", "tooManyPhotos",
                                "sharedPhoto"]

    @Test("Given the checked sagas, when reading the errors, then each one is some case's and each pair of checks meets")
    func everyErrorAndOrder() throws {
        let checked = try SagaCopyRulesContract.recorded().checked
        #expect(Set(checked.compactMap(\.error?.code)) == Set(Self.order))
        let pairs = ["noChildAndTwoRemovedWithOneID": "noChild", "duplicateChildAndBlankName": "duplicateChild",
                     "blankNameAndDuplicateEntry": "emptyChildName", "duplicateEntryAndSixPhotos": "duplicateEntry",
                     "sixPhotosOneRepeated": "tooManyPhotos"]
        for (name, code) in pairs {
            #expect(checked.first { $0.name == name }?.error?.code == code, "\(name)")
        }
    }

    @Test("Given a family larger than the limit on adding, when checked, then it passes")
    func noUpperLimit() throws {
        let checked = try SagaCopyRulesContract.recorded().checked
        #expect(checked.contains { $0.saga.children.count > PlayerProfile.maxChildren && $0.error == nil })
    }

    @Test("Given names Foundation trims to nothing, when checked, then each is refused; U+001F alone passes")
    func trimmedNames() throws {
        let checked = try SagaCopyRulesContract.recorded().checked
        #expect(checked.contains { $0.saga.children.map(\.name) == ["\u{200B}"] && $0.error?.code == "emptyChildName" })
        #expect(checked.contains { $0.saga.children.map(\.name) == ["\u{85}"] && $0.error?.code == "emptyChildName" })
        #expect(checked.contains { $0.saga.children.first?.name == "\u{1F}" && $0.error == nil })
    }

    @Test("Given a photo id that isn't a UUID, when checked, then it passes: refusing it is the file's")
    func photoIDsAreTheFiles() throws {
        let checked = try SagaCopyRulesContract.recorded().checked
        #expect(checked.contains { $0.saga.events.contains { $0.photoIDs.contains("p1") } && $0.error == nil })
    }

    @Test("Given the photo cases, when replacing, then each entry keeps all but its photos, which keep their order")
    func replacedKeepsTheRest() throws {
        for photos in try SagaCopyRulesContract.recorded().photos {
            #expect(photos.replaced.count == photos.saga.events.count)
            for (before, after) in zip(photos.saga.events, photos.replaced) {
                #expect(after.id == before.id && after.authorID == before.authorID && after.kind == before.kind
                    && after.contentID == before.contentID && after.childID == before.childID
                    && after.date == before.date && after.note == before.note)
                #expect(after.photoIDs == before.photoIDs.compactMap { photos.newIDs[$0] }, "\(photos.name)")
            }
        }
    }

    @Test("Given the whole record, when reading every photo id, then each is ASCII")
    func asciiPhotoIDs() throws {
        let record = try SagaCopyRulesContract.recorded()
        let ids = record.checked.flatMap { $0.saga.events.flatMap(\.photoIDs) }
            + record.photos.flatMap { $0.photoIDs + $0.newIDs.keys + $0.newIDs.values }
        #expect(ids.allSatisfy { $0.unicodeScalars.allSatisfy(\.isASCII) })
    }
}

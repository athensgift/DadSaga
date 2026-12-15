import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/family-edits.json`, replayed by Android's suite of the same name. The other tests are the record's
/// own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract family edits", .serialized)
struct ContractFamilyEditTests {
    /// The one test that writes `contract/rules/family-edits.json`.
    @Test("Given what My family showed and saved, when finding and applying the edit, then it is what the file records")
    func recordedEdits() throws {
        try Contract.check(try FamilyEditContract.recorded(), at: "rules/family-edits.json")
    }

    @Test("Given a duplicated id in what was shown, when finding the edit, then the first is the one compared")
    func firstOfADuplicateWins() throws {
        let differences = try FamilyEditContract.recorded().differences
        let same = try #require(differences.first { $0.name == "duplicateInShownSameAsFirst" })
        let other = try #require(differences.first { $0.name == "duplicateInShownSameAsSecond" })
        #expect(same.isEmpty)
        #expect(other.edit.changed.map(\.fields) == [["name"]])
    }

    @Test("Given a name shown as NFC and saved as NFD, when finding the edit, then the name is not a change")
    func canonicallyEquivalentNames() throws {
        let differences = try FamilyEditContract.recorded().differences
        let nfd = try #require(differences.first { $0.name == "nameAsNFD" })
        // Swift's `==` can't tell the forms apart, so the scalars show the golden still holds two.
        #expect(nfd.shown.first?.name.unicodeScalars.count == 4)
        #expect(nfd.edited.first?.name.unicodeScalars.count == 5)
        #expect(nfd.isEmpty)
        #expect(differences.first { $0.name == "nameAsNFDAndGender" }?.edit.changed.map(\.fields) == [["gender"]])
    }

    @Test("Given the differences, when reading them, then every field, an empty edit and a partner answer are there")
    func differencesCoverEachPart() throws {
        let edits = try FamilyEditContract.recorded().differences.map(\.edit)
        let fields = Set(edits.flatMap(\.changed).flatMap(\.fields))
        #expect(fields == ["accessory", "birthDay", "gender", "glasses", "hair", "hairColor", "name", "skinTone"])
        #expect(edits.contains { $0.changed.contains { $0.fields.count == fields.count } })
        #expect(edits.contains { $0.hasPartner == true } && edits.contains { $0.hasPartner == false })
        #expect(edits.contains { !$0.added.isEmpty } && edits.contains { $0.removedIDs.count > 1 })
    }

    @Test("Given the edits applied, when reading them, then every field is applied in one")
    func appliedCoversEachField() throws {
        let edits = try FamilyEditContract.recorded().applied.map(\.edit)
        let fields = Set(edits.flatMap(\.changed).flatMap(\.fields))
        #expect(fields == ["accessory", "birthDay", "gender", "glasses", "hair", "hairColor", "name", "skinTone"])
    }

    @Test("Given an edit applied, when reading the cases, then the last change wins and the first of an added id lands")
    func appliedTies() throws {
        let applied = try FamilyEditContract.recorded().applied
        let twice = try #require(applied.first { $0.name == "oneIDAddedTwice" })
        #expect(twice.result.last?.name == "Ίρις")
        let changes = try #require(applied.first { $0.name == "twoChangesForOneChild" })
        #expect(changes.result.map(\.name) == ["Β"])
        #expect(changes.result.map(\.gender) == ["girl"])
    }

    @Test("Given the recorded edits, when read back, then each is the edit it was written from")
    func editsRoundTrip() throws {
        for item in try FamilyEditContract.recorded().applied {
            #expect(EditCase(try item.edit.edit()) == item.edit, "\(item.name)")
        }
    }
}

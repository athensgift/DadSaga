import ContractTestSupport
import Foundation
import Testing

/// The harness that writes and checks `contract/` (ADR-0083 §6), tried on a temporary folder: it never touches the
/// repository's own files.
@Suite("Contract harness")
struct ContractHarnessTests {
    struct Card: Encodable {
        var id = "q-a"
        var xp = 10
        var link = "https://dadsaga.app/el"
    }

    let folder = FileManager.default.temporaryDirectory.appending(path: "contract-\(UUID().uuidString)")
    let record = [Contract.recordVariable: "1"]

    func text(_ path: String) throws -> String {
        try String(contentsOf: folder.appending(path: path), encoding: .utf8)
    }

    @Test("Given no recorded file, when checking, then it fails saying the file isn't recorded, and writes nothing")
    func missingFile() {
        #expect(throws: ContractMismatch(path: "contract/rules/cards.json", reason: .notRecorded)) {
            try Contract.check(Card(), at: "rules/cards.json", in: folder, environment: [:])
        }
        #expect(!FileManager.default.fileExists(atPath: folder.path))
    }

    @Test("Given record mode, when checking a new value, then the file is written with sorted keys and a last newline")
    func records() throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        try Contract.check(Card(), at: "rules/cards.json", in: folder, environment: record)
        #expect(try text("rules/cards.json") == """
        {
          "id" : "q-a",
          "link" : "https://dadsaga.app/el",
          "xp" : 10
        }

        """)
        try Contract.check(Card(), at: "rules/cards.json", in: folder, environment: [:])
    }

    @Test("Given a recorded file, when the value changes, then checking names the first line that differs and keeps the file")
    func staleFile() throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        try Contract.check(Card(), at: "cards.json", in: folder, environment: record)
        let before = try text("cards.json")
        let error = #expect(throws: ContractMismatch.self) {
            try Contract.check(Card(xp: 20), at: "cards.json", in: folder, environment: [:])
        }
        #expect(error == ContractMismatch(path: "contract/cards.json", reason: .stale(line: 4)))
        #expect(error?.description.hasPrefix("contract/cards.json is stale: line 4 differs.") == true)
        #expect(error?.description.contains("android/contract-pending.json") == true)
        #expect(try text("cards.json") == before)
    }

    @Test("Given a recorded file, when recording a changed value, then the file holds the new value")
    func recordsAgain() throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        try Contract.check(Card(), at: "cards.json", in: folder, environment: record)
        try Contract.check(Card(xp: 20), at: "cards.json", in: folder, environment: record)
        try Contract.check(Card(xp: 20), at: "cards.json", in: folder, environment: [:])
    }

    @Test("Given a recorded file, when recording the same value, then the file isn't written again")
    func recordsOnlyWhatChanged() throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        try Contract.check(Card(), at: "cards.json", in: folder, environment: record)
        let url = folder.appending(path: "cards.json")
        let long = Date(timeIntervalSince1970: 1_000_000)
        try FileManager.default.setAttributes([.modificationDate: long], ofItemAtPath: url.path)
        try Contract.check(Card(), at: "cards.json", in: folder, environment: record)
        let modified = try FileManager.default.attributesOfItem(atPath: url.path)[.modificationDate] as? Date
        #expect(modified == long)
    }

    @Test("Given record mode with CI set, when checking, then it fails and writes nothing: CI only checks")
    func recordingInCI() {
        #expect(throws: ContractMismatch(path: "contract/cards.json", reason: .recordingInCI)) {
            try Contract.check(Card(), at: "cards.json", in: folder, environment: record.merging(["CI": "true"]) { $1 })
        }
        #expect(!FileManager.default.fileExists(atPath: folder.path))
    }

    @Test("Given the repository, when looking for the contract folder, then it is the one with the README")
    func findsTheFolder() throws {
        let contract = try Contract.directory()
        #expect(contract.lastPathComponent == "contract")
        #expect(FileManager.default.fileExists(atPath: contract.appending(path: "README.md").path))
    }
}

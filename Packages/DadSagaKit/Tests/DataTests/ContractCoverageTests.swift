import ContractTestSupport
import Foundation
import Testing

/// Every file under `contract/` is an input or recorded by a Swift test (ADR-0083 §6): a deleted `Contract…` test
/// must not leave its file behind, frozen and still replayed by Kotlin.
@Suite("Contract coverage")
struct ContractCoverageTests {
    let folder = FileManager.default.temporaryDirectory.appending(path: "contract-coverage-\(UUID().uuidString)")

    func write(_ text: String, at path: String) throws {
        let url = folder.appending(path: path)
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try Data(text.utf8).write(to: url)
    }

    @Test("Given the repository, when listing contract/, then every file is an input or recorded by a Swift test")
    func noOrphans() throws {
        let orphans = try ContractCoverage.orphans(
            in: try Contract.directory(), recordedBy: ContractCoverage.testsDirectory()
        )
        #expect(orphans.isEmpty, "Recorded by no Swift test: \(orphans). Delete them, or record them again.")
    }

    @Test("Given files whose test is gone or commented out, when listing, then they are orphans; the rest pass")
    func findsAPlantedOrphan() throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        try write("    try Contract.check(Card(), at: \"rules/cards.json\")\n", at: "Tests/CardTests.swift")
        try write("""
            try Contract.check(Card(), at: "rules/harness.json", in: folder, environment: [:])
            // try Contract.check(Card(), at: "rules/disabled.json")
            """, at: "Tests/HarnessTests.swift")
        for path in ["rules/cards.json", "rules/harness.json", "rules/disabled.json", "README.md", "catalog/cards.json",
                     "content/invalid/a.b/expected.json", "hero-art/reference/dad.png", ".DS_Store"] {
            try write("{}", at: "contract/\(path)")
        }
        let orphans = try ContractCoverage.orphans(
            in: folder.appending(path: "contract"), recordedBy: folder.appending(path: "Tests")
        )
        #expect(orphans == ["rules/disabled.json", "rules/harness.json"])
    }
}

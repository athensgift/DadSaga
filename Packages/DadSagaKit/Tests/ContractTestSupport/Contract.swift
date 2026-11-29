import Foundation

/// A contract file that doesn't hold what the Swift core says now, or one that may not be written here.
public struct ContractMismatch: Error, Equatable, CustomStringConvertible {
    public enum Reason: Equatable, Sendable {
        /// No such file: it was never recorded.
        case notRecorded
        /// The first line, counted from 1, where the file and the Swift core part.
        case stale(line: Int)
        /// Record mode with `CI` set: CI only checks.
        case recordingInCI
    }

    /// From the repository's root, e.g. `contract/content/catalog.json`.
    public let path: String
    public let reason: Reason

    public init(path: String, reason: Reason) {
        self.path = path
        self.reason = reason
    }

    public var description: String {
        let record = "DADSAGA_RECORD_CONTRACT=1 swift test --build-system swiftbuild --filter Contract"
        // Android's build reads the design tokens in place, and its smoke replays the bundled cards in place, so
        // neither is ever pending (ADR-0086 §3, ADR-0084 §3).
        let next = if path == "contract/design-tokens.json" {
            "then commit it: Android's build generates its tokens from it (ADR-0086)."
        } else if path.hasPrefix("contract/smoke/") {
            "then commit it: Android reads the same cards, so it follows, and nothing is pending (ADR-0084 §3)."
        } else {
            "then port the Kotlin or list the file in android/contract-pending.json (ADR-0083 §6)."
        }
        switch reason {
        case .notRecorded:
            return "\(path) isn't recorded. Record it (\(record)), \(next)"
        case .stale(let line):
            return "\(path) is stale: line \(line) differs. If the change is meant, record again (\(record)), \(next)"
        case .recordingInCI:
            return "\(path) can't be recorded with CI set: CI only checks. Record on a Mac and commit the file."
        }
    }
}

/// Writes and checks the files under `contract/`, which the Kotlin tests replay (ADR-0083 §6, ADR-0084 §3).
///
/// - Unset, `check` compares bytes, locally and in CI alike.
/// - With `DADSAGA_RECORD_CONTRACT=1` it writes the file when its bytes differ, and passes.
/// - With `CI` set as well it throws: a contract is recorded on a Mac and committed.
public enum Contract {
    public static let recordVariable = "DADSAGA_RECORD_CONTRACT"

    /// - Parameter path: under `contract/`, e.g. `content/catalog.json`.
    public static func check(_ value: some Encodable, at path: String) throws {
        try check(value, at: path, in: try directory(), environment: ProcessInfo.processInfo.environment)
    }

    /// The harness's own tests pass a temporary directory and an environment of their own.
    public static func check(
        _ value: some Encodable, at path: String, in directory: URL, environment: [String: String]
    ) throws {
        let url = directory.appending(path: path)
        let name = "contract/\(path)"
        let expected = try encoded(value)
        let recorded = try? Data(contentsOf: url)
        guard environment[recordVariable] == "1" else {
            guard let recorded else { throw ContractMismatch(path: name, reason: .notRecorded) }
            guard recorded == expected else {
                throw ContractMismatch(path: name, reason: .stale(line: firstDifferentLine(recorded, expected)))
            }
            return
        }
        guard environment["CI"] == nil else { throw ContractMismatch(path: name, reason: .recordingInCI) }
        guard recorded != expected else { return }
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try expected.write(to: url, options: .atomic)
    }

    /// The one format of every recorded file: sorted keys, two-space indentation, UTF-8, one trailing newline. Arrays
    /// keep the order the rule gives; a test sorts a set before it exports it.
    public static func encoded(_ value: some Encodable) throws -> Data {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys, .withoutEscapingSlashes]
        return try encoder.encode(value) + Data("\n".utf8)
    }

    /// The repository's `contract/` folder: in the first folder above this file that has `contract/README.md`.
    public static func directory(from file: String = #filePath) throws -> URL {
        var folder = URL(filePath: file).deletingLastPathComponent()
        while folder.path != "/" {
            let contract = folder.appending(path: "contract")
            if FileManager.default.fileExists(atPath: contract.appending(path: "README.md").path) { return contract }
            folder = folder.deletingLastPathComponent()
        }
        throw CocoaError(.fileNoSuchFile, userInfo: [NSFilePathErrorKey: "contract/README.md"])
    }

    private static func firstDifferentLine(_ recorded: Data, _ expected: Data) -> Int {
        let old = recorded.split(separator: UInt8(ascii: "\n"), omittingEmptySubsequences: false)
        let new = expected.split(separator: UInt8(ascii: "\n"), omittingEmptySubsequences: false)
        return (Array(zip(old, new)).firstIndex { $0 != $1 } ?? min(old.count, new.count)) + 1
    }
}

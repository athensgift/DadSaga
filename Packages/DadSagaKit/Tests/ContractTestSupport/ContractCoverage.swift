import Foundation

/// Which files under `contract/` no Swift test records any more (ADR-0083 §6). `Contract.check` compares one path per
/// call, so a deleted `Contract…` test would leave its file frozen, still replayed by Kotlin and green: this finds it.
public enum ContractCoverage {
    /// The inputs, kept by hand or by a tool, never recorded by a test (`contract/README.md`).
    public static let inputs = ["README.md", "catalog/", "content/invalid/", "content/valid/", "hero-art/reference/"]

    /// The files under `contract/` that are neither an input nor recorded by a test under `tests`, sorted, each as a
    /// path under `contract/`.
    public static func orphans(in contract: URL, recordedBy tests: URL) throws -> [String] {
        let recorded = try recordedPaths(in: tests)
        return try files(in: contract)
            .filter { path in !inputs.contains { path == $0 || $0.hasSuffix("/") && path.hasPrefix($0) } }
            .filter { !recorded.contains($0) }
            .sorted()
    }

    /// Every path a Swift test under `tests` records: the literal `at:` of each line that starts with
    /// `try Contract.check(` and writes to the repository's `contract/`. A call is kept on one line; a commented-out
    /// one doesn't count, and the harness's own calls pass `in:` a temporary folder and are left out.
    public static func recordedPaths(in tests: URL) throws -> Set<String> {
        let call = /^[ \t]*try Contract\.check\(.*,[ \t]*at:[ \t]*"([^"]+)"[ \t]*\)[ \t]*$/
        var paths = Set<String>()
        for file in try files(in: tests) where file.hasSuffix(".swift") {
            let source = try String(contentsOf: tests.appending(path: file), encoding: .utf8)
            for line in source.split(separator: "\n") {
                if let match = line.wholeMatch(of: call) { paths.insert(String(match.1)) }
            }
        }
        return paths
    }

    /// The package's `Tests/` folder, the one above this file's.
    public static func testsDirectory(from file: String = #filePath) -> URL {
        URL(filePath: file).deletingLastPathComponent().deletingLastPathComponent()
    }

    /// The regular files under `folder`, hidden ones (`.DS_Store`) left out, as paths relative to it.
    private static func files(in folder: URL) throws -> [String] {
        let root = folder.standardizedFileURL.path(percentEncoded: false)
        let prefix = root.hasSuffix("/") ? root : root + "/"
        guard let walk = FileManager.default.enumerator(
            at: folder, includingPropertiesForKeys: [.isRegularFileKey], options: [.skipsHiddenFiles]
        ) else { return [] }
        return try walk.compactMap { item in
            guard let url = item as? URL, try url.resourceValues(forKeys: [.isRegularFileKey]).isRegularFile == true
            else { return nil }
            return String(url.standardizedFileURL.path(percentEncoded: false).dropFirst(prefix.count))
        }
    }
}

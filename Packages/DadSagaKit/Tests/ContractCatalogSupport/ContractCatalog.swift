import ContractTestSupport
import Data
import Domain
import Foundation

/// The frozen fixture catalog in `contract/catalog/`, loaded the way the app loads the bundled content: through
/// `BundledContentRepository`, so the same DTOs, mappers and validator read it.
public enum ContractCatalog {
    /// The files `BundledContentRepository` reads, without `.json`.
    public static let resources = [
        "worlds", "quests", "bosses", "firsts", "heroes", "gear", "titles", "skills", "appearance"
    ]

    /// - Parameter invalidCase: a folder of `contract/content/invalid/`, whose resource files replace the catalog's.
    public static func load(invalidCase: String? = nil) async throws -> ContentCatalog {
        let contract = try Contract.directory()
        let files = FileManager.default
        // A plain folder is a bundle to `Bundle(url:)`: its files are its resources.
        let folder = files.temporaryDirectory.appending(path: "contract-catalog-\(UUID().uuidString)")
        try files.createDirectory(at: folder, withIntermediateDirectories: true)
        defer { try? files.removeItem(at: folder) }
        for resource in resources {
            let file = "\(resource).json"
            let replacement = invalidCase.map { contract.appending(path: "content/invalid/\($0)/\(file)") }
            let source = replacement.flatMap { files.fileExists(atPath: $0.path) ? $0 : nil }
                ?? contract.appending(path: "catalog/\(file)")
            try files.copyItem(at: source, to: folder.appending(path: file))
        }
        guard let bundle = Bundle(url: folder) else { throw CocoaError(.fileReadUnknown) }
        return try await BundledContentRepository(dataSource: JSONResourceDataSource(bundle: bundle)).fetchCatalog()
    }

    /// The cases of `contract/content/invalid/`, by folder name, sorted.
    public static func invalidCases() throws -> [String] {
        let folder = try Contract.directory().appending(path: "content/invalid")
        return try FileManager.default.contentsOfDirectory(atPath: folder.path).filter { !$0.hasPrefix(".") }.sorted()
    }

    /// What a case's `expected.json` says: the error's code and its labels.
    public static func expectedError(of invalidCase: String) throws -> [String: String] {
        let url = try Contract.directory().appending(path: "content/invalid/\(invalidCase)/expected.json")
        return try JSONDecoder().decode([String: String].self, from: Data(contentsOf: url))
    }
}

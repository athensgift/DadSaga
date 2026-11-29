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

    /// - Parameter overlay: a case's folder under `contract/content/`, e.g. `invalid/emptyTip`, whose resource files
    ///   replace the catalog's.
    public static func load(overlay: String? = nil) async throws -> ContentCatalog {
        let contract = try Contract.directory()
        let files = FileManager.default
        // A plain folder is a bundle to `Bundle(url:)`: its files are its resources.
        let folder = files.temporaryDirectory.appending(path: "contract-catalog-\(UUID().uuidString)")
        try files.createDirectory(at: folder, withIntermediateDirectories: true)
        defer { try? files.removeItem(at: folder) }
        for resource in resources {
            let file = "\(resource).json"
            let replacement = overlay.map { contract.appending(path: "content/\($0)/\(file)") }
            let source = replacement.flatMap { files.fileExists(atPath: $0.path) ? $0 : nil }
                ?? contract.appending(path: "catalog/\(file)")
            try files.copyItem(at: source, to: folder.appending(path: file))
        }
        guard let bundle = Bundle(url: folder) else { throw CocoaError(.fileReadUnknown) }
        return try await BundledContentRepository(dataSource: JSONResourceDataSource(bundle: bundle)).fetchCatalog()
    }

    /// The cases of `contract/content/<kind>/` (`invalid` or `valid`), by folder name, sorted. Dot-files aren't cases.
    public static func cases(_ kind: String) throws -> [String] {
        let folder = try Contract.directory().appending(path: "content/\(kind)")
        return try FileManager.default.contentsOfDirectory(atPath: folder.path).filter { !$0.hasPrefix(".") }.sorted()
    }

    /// The resource files a case holds, without `expected.json`.
    public static func files(of overlay: String) throws -> [String] {
        let folder = try Contract.directory().appending(path: "content/\(overlay)")
        return try FileManager.default.contentsOfDirectory(atPath: folder.path)
            .filter { !$0.hasPrefix(".") && $0 != "expected.json" }.sorted()
    }

    /// Whether a case's file is, byte for byte, the catalog's.
    public static func isUnchanged(_ file: String, of overlay: String) throws -> Bool {
        let contract = try Contract.directory()
        return try Data(contentsOf: contract.appending(path: "content/\(overlay)/\(file)"))
            == (try? Data(contentsOf: contract.appending(path: "catalog/\(file)")))
    }

    /// A file of `contract/catalog/` as written, before any mapper: a list of JSON objects.
    public static func rawFile(_ resource: String) throws -> [[String: Any]] {
        let url = try Contract.directory().appending(path: "catalog/\(resource).json")
        return try JSONSerialization.jsonObject(with: Data(contentsOf: url)) as? [[String: Any]] ?? []
    }

    /// What a case's `expected.json` says: the error's code and its labels.
    public static func expectedError(of invalidCase: String) throws -> [String: String] {
        let url = try Contract.directory().appending(path: "content/invalid/\(invalidCase)/expected.json")
        return try JSONDecoder().decode([String: String].self, from: Data(contentsOf: url))
    }
}

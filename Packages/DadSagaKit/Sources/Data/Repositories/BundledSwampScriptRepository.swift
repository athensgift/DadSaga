import Application
import Domain
import Foundation

/// `SwampScriptRepository` backed by the bundled `Games/swamp-night.json` (ADR-0133 §3). It stays out of the content
/// catalog, so a script that can't be read closes the game alone.
public actor BundledSwampScriptRepository: SwampScriptRepository {
    private let dataSource: JSONResourceDataSource
    private var cached: SwampScript?

    public init(dataSource: JSONResourceDataSource = JSONResourceDataSource()) {
        self.dataSource = dataSource
    }

    public func fetchScript() async throws -> SwampScript {
        if let cached { return cached }
        // By its name alone: the bundle's resources are flattened.
        let script = try dataSource.decode(SwampScriptDTO.self, resource: "swamp-night").toDomain()
        try GameScriptValidator.validate(script.pools)
        cached = script
        return script
    }
}

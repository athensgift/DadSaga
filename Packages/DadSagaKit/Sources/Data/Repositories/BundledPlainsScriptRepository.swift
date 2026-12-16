import Application
import Domain
import Foundation

/// `PlainsScriptRepository` backed by the bundled `Games/plains-morning.json` (ADR-0140 §3). It stays out of the content
/// catalog, so a script that can't be read closes the game alone.
public actor BundledPlainsScriptRepository: PlainsScriptRepository {
    private let dataSource: JSONResourceDataSource
    private var cached: PlainsScript?

    public init(dataSource: JSONResourceDataSource = JSONResourceDataSource()) {
        self.dataSource = dataSource
    }

    public func fetchScript() async throws -> PlainsScript {
        if let cached { return cached }
        // By its name alone: the bundle's resources are flattened.
        let script = try dataSource.decode(PlainsScriptDTO.self, resource: "plains-morning").toDomain()
        try GameScriptValidator.validate(script.pools)
        cached = script
        return script
    }
}

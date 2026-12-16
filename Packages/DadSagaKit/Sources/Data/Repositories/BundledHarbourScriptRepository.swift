import Application
import Domain
import Foundation

/// `HarbourScriptRepository` backed by the bundled `Games/harbour-evening.json` (ADR-0137 §3). It stays out of the content
/// catalog, so a script that can't be read closes the game alone.
public actor BundledHarbourScriptRepository: HarbourScriptRepository {
    private let dataSource: JSONResourceDataSource
    private var cached: HarbourScript?

    public init(dataSource: JSONResourceDataSource = JSONResourceDataSource()) {
        self.dataSource = dataSource
    }

    public func fetchScript() async throws -> HarbourScript {
        if let cached { return cached }
        // By its name alone: the bundle's resources are flattened.
        let script = try dataSource.decode(HarbourScriptDTO.self, resource: "harbour-evening").toDomain()
        try GameScriptValidator.validate(script.pools)
        cached = script
        return script
    }
}

import Application
import Domain
import Foundation

/// `RainScriptRepository` backed by the bundled `Games/rainy-day.json` (ADR-0143 §3). It stays out of the content
/// catalog, so a script that can't be read closes the game alone.
public actor BundledRainScriptRepository: RainScriptRepository {
    private let dataSource: JSONResourceDataSource
    private var cached: RainScript?

    public init(dataSource: JSONResourceDataSource = JSONResourceDataSource()) {
        self.dataSource = dataSource
    }

    public func fetchScript() async throws -> RainScript {
        if let cached { return cached }
        // By its name alone: the bundle's resources are flattened.
        let script = try dataSource.decode(RainScriptDTO.self, resource: "rainy-day").toDomain()
        try GameScriptValidator.validate(script.pools)
        cached = script
        return script
    }
}

import Application
import Domain
import Foundation

/// `WhyScriptRepository` backed by the bundled `Games/why-night.json` (ADR-0144 §3). It stays out of the content
/// catalog, so a script that can't be read closes the game alone.
public actor BundledWhyScriptRepository: WhyScriptRepository {
    private let dataSource: JSONResourceDataSource
    private var cached: WhyScript?

    public init(dataSource: JSONResourceDataSource = JSONResourceDataSource()) {
        self.dataSource = dataSource
    }

    public func fetchScript() async throws -> WhyScript {
        if let cached { return cached }
        // By its name alone: the bundle's resources are flattened.
        let script = try dataSource.decode(WhyScriptDTO.self, resource: "why-night").toDomain()
        try GameScriptValidator.validate(script.pools)
        try WhyStoryValidator.validate(script.stories)
        cached = script
        return script
    }
}

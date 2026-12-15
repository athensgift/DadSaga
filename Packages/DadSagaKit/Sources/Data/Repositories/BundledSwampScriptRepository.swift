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
        try Self.validate(script)
        cached = script
        return script
    }

    /// The game says one line of a pool at each moment, so none may be empty, nor any line blank in a language.
    static func validate(_ script: SwampScript) throws {
        for (name, lines) in script.pools {
            let texts = lines.flatMap { [$0.text.el, $0.text.en] }
            guard !texts.isEmpty, texts.allSatisfy({ !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }) else {
                throw ContentDataError.emptyText(itemID: name)
            }
        }
    }
}

import Domain

/// Port for the words of the Swamp's night (ADR-0133 §3). Implemented in the Data layer.
public protocol SwampScriptRepository: Sendable {
    func fetchScript() async throws -> SwampScript
}

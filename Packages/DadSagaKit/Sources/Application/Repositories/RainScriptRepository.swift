import Domain

/// Port for the words of the rainy day (ADR-0143 §3). Implemented in the Data layer.
public protocol RainScriptRepository: Sendable {
    func fetchScript() async throws -> RainScript
}

import Domain

/// Port for the words of the Plains' morning (ADR-0140 §3). Implemented in the Data layer.
public protocol PlainsScriptRepository: Sendable {
    func fetchScript() async throws -> PlainsScript
}

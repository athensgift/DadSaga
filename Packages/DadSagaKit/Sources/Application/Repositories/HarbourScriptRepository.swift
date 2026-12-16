import Domain

/// Port for the words of the Harbour's evening (ADR-0137 §3). Implemented in the Data layer.
public protocol HarbourScriptRepository: Sendable {
    func fetchScript() async throws -> HarbourScript
}

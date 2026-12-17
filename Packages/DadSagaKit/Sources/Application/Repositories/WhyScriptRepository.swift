import Domain

/// Port for the words of the Kingdom of Why's nights (ADR-0144 §3). Implemented in the Data layer.
public protocol WhyScriptRepository: Sendable {
    func fetchScript() async throws -> WhyScript
}

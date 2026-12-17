import Domain

/// The words a night in the Kingdom of Why needs to start (ADR-0144). It has no sound.
public protocol GetWhyNightUseCase: Sendable {
    func execute() async throws -> WhyScript
}

public struct DefaultGetWhyNightUseCase: GetWhyNightUseCase {
    private let scripts: any WhyScriptRepository

    public init(scripts: any WhyScriptRepository) {
        self.scripts = scripts
    }

    public func execute() async throws -> WhyScript {
        try await scripts.fetchScript()
    }
}

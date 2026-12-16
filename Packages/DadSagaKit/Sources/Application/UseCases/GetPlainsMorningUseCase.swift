import Domain

/// The words the Plains' morning needs to start (ADR-0140). It has no sound.
public protocol GetPlainsMorningUseCase: Sendable {
    func execute() async throws -> PlainsScript
}

public struct DefaultGetPlainsMorningUseCase: GetPlainsMorningUseCase {
    private let scripts: any PlainsScriptRepository

    public init(scripts: any PlainsScriptRepository) {
        self.scripts = scripts
    }

    public func execute() async throws -> PlainsScript {
        try await scripts.fetchScript()
    }
}

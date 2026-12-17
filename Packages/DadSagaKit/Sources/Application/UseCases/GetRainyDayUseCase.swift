import Domain

/// The words the rainy day needs to start (ADR-0143). It has no sound.
public protocol GetRainyDayUseCase: Sendable {
    func execute() async throws -> RainScript
}

public struct DefaultGetRainyDayUseCase: GetRainyDayUseCase {
    private let scripts: any RainScriptRepository

    public init(scripts: any RainScriptRepository) {
        self.scripts = scripts
    }

    public func execute() async throws -> RainScript {
        try await scripts.fetchScript()
    }
}

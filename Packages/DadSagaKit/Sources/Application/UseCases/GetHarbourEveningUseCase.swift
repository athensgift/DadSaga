import Domain
import Foundation

/// What the Harbour's evening needs to start (ADR-0137).
public struct HarbourEveningMaterial: Equatable, Sendable {
    public let script: HarbourScript
    /// The song he tries out; `nil` when it can't be read, and then he only hums.
    public let lullaby: URL?

    public init(script: HarbourScript, lullaby: URL?) {
        self.script = script
        self.lullaby = lullaby
    }
}

public protocol GetHarbourEveningUseCase: Sendable {
    func execute() async throws -> HarbourEveningMaterial
}

public struct DefaultGetHarbourEveningUseCase: GetHarbourEveningUseCase {
    private let scripts: any HarbourScriptRepository
    private let soundtracks: any SoundtrackRepository

    public init(scripts: any HarbourScriptRepository, soundtracks: any SoundtrackRepository) {
        self.scripts = scripts
        self.soundtracks = soundtracks
    }

    public func execute() async throws -> HarbourEveningMaterial {
        try await HarbourEveningMaterial(script: scripts.fetchScript(), lullaby: soundtracks.lullaby())
    }
}

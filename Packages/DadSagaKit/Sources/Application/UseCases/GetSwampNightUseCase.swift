import Domain
import Foundation

/// What the Swamp's night needs to start (ADR-0133).
public struct SwampNightMaterial: Equatable, Sendable {
    public let script: SwampScript
    /// The song he sings; `nil` when it can't be read, and then he only hums.
    public let lullaby: URL?

    public init(script: SwampScript, lullaby: URL?) {
        self.script = script
        self.lullaby = lullaby
    }
}

public protocol GetSwampNightUseCase: Sendable {
    func execute() async throws -> SwampNightMaterial
}

public struct DefaultGetSwampNightUseCase: GetSwampNightUseCase {
    private let scripts: any SwampScriptRepository
    private let soundtracks: any SoundtrackRepository

    public init(scripts: any SwampScriptRepository, soundtracks: any SoundtrackRepository) {
        self.scripts = scripts
        self.soundtracks = soundtracks
    }

    public func execute() async throws -> SwampNightMaterial {
        try await SwampNightMaterial(script: scripts.fetchScript(), lullaby: soundtracks.lullaby())
    }
}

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
    /// One of the film's tracks (ADR-0133 §6).
    static let lullabyID = "music-box-lullaby"

    private let scripts: any SwampScriptRepository
    private let soundtracks: any SoundtrackRepository

    public init(scripts: any SwampScriptRepository, soundtracks: any SoundtrackRepository) {
        self.scripts = scripts
        self.soundtracks = soundtracks
    }

    /// Music that can't be read never stops the night.
    public func execute() async throws -> SwampNightMaterial {
        let script = try await scripts.fetchScript()
        let tracks = try? await soundtracks.fetchSoundtracks()
        return SwampNightMaterial(script: script, lullaby: tracks?.first { $0.id == Self.lullabyID }?.audioURL)
    }
}

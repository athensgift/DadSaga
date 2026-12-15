import Application
import Domain
import Foundation
import Testing

@Suite("GetSwampNightUseCase")
struct GetSwampNightUseCaseTests {
    private struct Unreadable: Error {}

    private struct StubScripts: SwampScriptRepository {
        var script: SwampScript?
        func fetchScript() async throws -> SwampScript {
            guard let script else { throw Unreadable() }
            return script
        }
    }

    private struct NoSoundtracks: SoundtrackRepository {
        func fetchSoundtracks() async throws -> [Soundtrack] { throw Unreadable() }
    }

    private static let lullaby = Soundtrack(
        id: "music-box-lullaby",
        title: LocalizedText(el: "Νανούρισμα", en: "Lullaby"),
        mood: LocalizedText(el: "Αργό", en: "Slow"),
        artist: "Dad",
        licence: .original,
        audioURL: URL(fileURLWithPath: "/lullaby.m4a")
    )

    private static let script = SwampScript(
        opening: [SwampLine(text: LocalizedText(el: "Νύχτα", en: "Night"))],
        comforts: [:], holding: [], gently: [], awake: [], drowsy: [], foundEndings: [], unfoundEndings: []
    )

    @Test("Given the film's tracks, when the night starts, then it has its script and the lullaby")
    func material() async throws {
        let useCase = DefaultGetSwampNightUseCase(
            scripts: StubScripts(script: Self.script),
            soundtracks: StubSoundtrackRepository(soundtracks: [SagaFilmUseCaseTests.music, Self.lullaby])
        )
        let material = try await useCase.execute()
        #expect(material == SwampNightMaterial(script: Self.script, lullaby: Self.lullaby.audioURL))
    }

    @Test("Given music that can't be read, when the night starts, then it starts without a song")
    func noMusic() async throws {
        let useCase = DefaultGetSwampNightUseCase(scripts: StubScripts(script: Self.script), soundtracks: NoSoundtracks())
        #expect(try await useCase.execute() == SwampNightMaterial(script: Self.script, lullaby: nil))
    }

    @Test("Given a script that can't be read, when the night starts, then the error reaches the screen")
    func noScript() async {
        let useCase = DefaultGetSwampNightUseCase(scripts: StubScripts(), soundtracks: NoSoundtracks())
        await #expect(throws: Unreadable.self) { try await useCase.execute() }
    }
}

import Application
import Domain
import Foundation
import Testing

@Suite("GetHarbourEveningUseCase")
struct GetHarbourEveningUseCaseTests {
    private struct Unreadable: Error {}

    private struct StubScripts: HarbourScriptRepository {
        var script: HarbourScript?
        func fetchScript() async throws -> HarbourScript {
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

    private static let script = HarbourScript(
        opening: [GameLine(text: LocalizedText(el: "Σούρουπο", en: "Dusk"))],
        openingBorn: [], crate: [], choosing: [], gently: [],
        seat: HarbourScript.Seat(start: [], gull: [], lowered: [], straightened: [], buckled: [], liftedOut: []),
        cot: HarbourScript.Cot(start: [], gifts: [:], mattress: [], turnedDown: []),
        lamp: HarbourScript.Lamp(start: [], helpers: [:]),
        song: HarbourScript.Song(start: [], verse: [], chorus: []),
        sea: [], closing: []
    )

    @Test("Given the film's tracks, when the evening starts, then it has its script and the lullaby")
    func material() async throws {
        let useCase = DefaultGetHarbourEveningUseCase(
            scripts: StubScripts(script: Self.script),
            soundtracks: StubSoundtrackRepository(soundtracks: [SagaFilmUseCaseTests.music, Self.lullaby])
        )
        let material = try await useCase.execute()
        #expect(material == HarbourEveningMaterial(script: Self.script, lullaby: Self.lullaby.audioURL))
    }

    @Test("Given music that can't be read, when the evening starts, then it starts without a song")
    func noMusic() async throws {
        let useCase = DefaultGetHarbourEveningUseCase(scripts: StubScripts(script: Self.script), soundtracks: NoSoundtracks())
        #expect(try await useCase.execute() == HarbourEveningMaterial(script: Self.script, lullaby: nil))
    }

    @Test("Given a script that can't be read, when the evening starts, then the error reaches the screen")
    func noScript() async {
        let useCase = DefaultGetHarbourEveningUseCase(scripts: StubScripts(), soundtracks: NoSoundtracks())
        await #expect(throws: Unreadable.self) { try await useCase.execute() }
    }
}

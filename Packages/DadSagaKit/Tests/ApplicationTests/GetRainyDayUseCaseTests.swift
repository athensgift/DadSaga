import Application
import Domain
import Testing

@Suite("GetRainyDayUseCase")
struct GetRainyDayUseCaseTests {
    private struct Unreadable: Error {}

    private struct StubScripts: RainScriptRepository {
        var script: RainScript?
        func fetchScript() async throws -> RainScript {
            guard let script else { throw Unreadable() }
            return script
        }
    }

    @Test("Given the script, when the day starts, then it has its words")
    func script() async throws {
        let script = RainScript(
            opening: [GameLine(text: LocalizedText(el: "Βρέχει", en: "It's raining"))],
            refusals: [:], keptFeet: [], chose: [:], bootsOn: [], refusedHats: [], bucketOn: [], firstSplash: [],
            goatWet: [], together: [], preferredAnother: [], goatsTurn: [], closing: []
        )
        #expect(try await DefaultGetRainyDayUseCase(scripts: StubScripts(script: script)).execute() == script)
    }

    @Test("Given a script that can't be read, when the day starts, then the error reaches the screen")
    func noScript() async {
        let useCase = DefaultGetRainyDayUseCase(scripts: StubScripts())
        await #expect(throws: Unreadable.self) { try await useCase.execute() }
    }
}

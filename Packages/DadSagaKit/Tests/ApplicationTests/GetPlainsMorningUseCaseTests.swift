import Application
import Domain
import Testing

@Suite("GetPlainsMorningUseCase")
struct GetPlainsMorningUseCaseTests {
    private struct Unreadable: Error {}

    private struct StubScripts: PlainsScriptRepository {
        var script: PlainsScript?
        func fetchScript() async throws -> PlainsScript {
            guard let script else { throw Unreadable() }
            return script
        }
    }

    @Test("Given the script, when the morning starts, then it has its words")
    func script() async throws {
        let script = PlainsScript(
            opening: [GameLine(text: LocalizedText(el: "Πρωί", en: "Morning"))],
            ways: [:], finds: [:], surprises: [:], sat: [], hand: [], closing: []
        )
        #expect(try await DefaultGetPlainsMorningUseCase(scripts: StubScripts(script: script)).execute() == script)
    }

    @Test("Given a script that can't be read, when the morning starts, then the error reaches the screen")
    func noScript() async {
        let useCase = DefaultGetPlainsMorningUseCase(scripts: StubScripts())
        await #expect(throws: Unreadable.self) { try await useCase.execute() }
    }
}

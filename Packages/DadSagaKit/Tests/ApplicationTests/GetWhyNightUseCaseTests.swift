import Application
import Domain
import Testing

@Suite("GetWhyNightUseCase")
struct GetWhyNightUseCaseTests {
    private struct Unreadable: Error {}

    private struct StubScripts: WhyScriptRepository {
        var script: WhyScript?
        func fetchScript() async throws -> WhyScript {
            guard let script else { throw Unreadable() }
            return script
        }
    }

    @Test("Given the script, when the night starts, then it has its words")
    func script() async throws {
        let script = WhyScript(stories: [], pillow: [GameLine(text: LocalizedText(el: "Αύριο", en: "Tomorrow"))])
        #expect(try await DefaultGetWhyNightUseCase(scripts: StubScripts(script: script)).execute() == script)
    }

    @Test("Given a script that can't be read, when the night starts, then the error reaches the screen")
    func noScript() async {
        let useCase = DefaultGetWhyNightUseCase(scripts: StubScripts())
        await #expect(throws: Unreadable.self) { try await useCase.execute() }
    }
}

import Application
import Domain
import Foundation
import SagaMusic
import Testing
@testable import Data

@Suite("BundledHarbourScriptRepository")
struct BundledHarbourScriptRepositoryTests {
    @Test("Given the bundled script, when fetching, then every pool has lines in el and en that fit the screen")
    func bundled() async throws {
        let script = try await BundledHarbourScriptRepository().fetchScript()

        #expect(script.pools.count == 30)
        checkLinesFit(script.pools)
    }

    @Test("Given the bundled script, when reading its sources, then each is a card of the Harbour")
    func sources() async throws {
        let script = try await BundledHarbourScriptRepository().fetchScript()
        let catalog = try await BundledContentRepository().fetchCatalog()

        checkSources(script.pools, worldID: HarbourEvening.worldID, in: catalog)
        // What the car seat and the cot teach comes from their cards, whichever line is picked.
        for (name, lines) in script.pools where name.hasPrefix("cot.") && name != "cot.start" {
            #expect(lines.allSatisfy { $0.sourceCardID == "q-w0-sleep-space" }, "\(name)")
        }
        for lines in [script.seat.lowered, script.seat.liftedOut] {
            #expect(lines.allSatisfy { $0.sourceCardID == "q-w0-car-seat" })
        }
        #expect(script.closing.contains { $0.sourceCardID == "q-w0-systems-check" })
    }

    @Test("Given a script whose every line says where it stands in the file, when mapping it, then no two pools are swapped")
    func mapping() throws {
        let url = try JSONResourceDataSource().url(of: "harbour-evening.json")
        let file = try JSONSerialization.jsonObject(with: Data(contentsOf: url))
        let named = try JSONSerialization.data(withJSONObject: Self.sayingWhere(file))
        let script = try JSONDecoder().decode(HarbourScriptDTO.self, from: named).toDomain()
        for (name, lines) in script.pools { #expect(Set(lines.map(\.text.el)) == [name]) }
    }

    /// The same file, with the path of its pool as the words of each line.
    private static func sayingWhere(_ value: Any, path: [String] = []) -> Any {
        if let object = value as? [String: Any] {
            return Dictionary(uniqueKeysWithValues: object.map { ($0, sayingWhere($1, path: path + [$0])) }) as [String: Any]
        }
        let name = path.joined(separator: ".")
        return [["el": name, "en": name]]
    }

    @Test("Given the bundled script and music, when the evening starts, then its song is one of the bundled tracks")
    func lullaby() async throws {
        let useCase = DefaultGetHarbourEveningUseCase(
            scripts: BundledHarbourScriptRepository(),
            soundtracks: BundledSoundtrackRepository(bundle: SagaMusic.bundle)
        )
        let lullaby = try #require(try await useCase.execute().lullaby)
        #expect(FileManager.default.fileExists(atPath: lullaby.path))
    }

    @Test("Given a bundle without the script, when fetching, then it throws")
    func missing() async {
        let repository = BundledHarbourScriptRepository(dataSource: JSONResourceDataSource(bundle: SagaMusic.bundle))
        await #expect(throws: ContentDataError.missingResource("harbour-evening")) { try await repository.fetchScript() }
    }
}

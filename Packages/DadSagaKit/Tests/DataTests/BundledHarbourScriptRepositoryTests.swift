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

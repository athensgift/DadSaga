import Application
import Domain
import Foundation
import SagaMusic
import Testing
@testable import Data

@Suite("BundledSwampScriptRepository")
struct BundledSwampScriptRepositoryTests {
    @Test("Given the bundled script, when fetching, then every pool has lines in el and en that fit the screen")
    func bundled() async throws {
        let script = try await BundledSwampScriptRepository().fetchScript()

        #expect(script.pools.count == 22)
        checkLinesFit(script.pools)
    }

    @Test("Given the bundled script, when reading its sources, then each is a card of the Swamp, and both endings have one")
    func sources() async throws {
        let script = try await BundledSwampScriptRepository().fetchScript()
        let catalog = try await BundledContentRepository().fetchCatalog()

        checkSources(script.pools, worldID: SwampNight.worldID, in: catalog)
        #expect(script.foundEndings.contains { $0.sourceCardID == "q-w1-cot-check" })
        #expect(script.unfoundEndings.contains { $0.sourceCardID == "q-w1-cot-check" })
        #expect(script.unfoundEndings.contains { $0.sourceCardID == "b-w1-endless-cry" })
    }

    @Test("Given the bundled script and music, when the night starts, then its lullaby is one of the bundled tracks")
    func lullaby() async throws {
        let useCase = DefaultGetSwampNightUseCase(
            scripts: BundledSwampScriptRepository(),
            soundtracks: BundledSoundtrackRepository(bundle: SagaMusic.bundle)
        )
        let lullaby = try #require(try await useCase.execute().lullaby)
        #expect(FileManager.default.fileExists(atPath: lullaby.path))
    }

    @Test("Given a bundle without the script, when fetching, then it throws")
    func missing() async {
        let repository = BundledSwampScriptRepository(dataSource: JSONResourceDataSource(bundle: SagaMusic.bundle))
        await #expect(throws: ContentDataError.missingResource("swamp-night")) { try await repository.fetchScript() }
    }
}

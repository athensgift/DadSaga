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
        for (name, lines) in script.pools {
            #expect(!lines.isEmpty, "\(name)")
            for line in lines {
                let limit = line.sourceCardID == nil ? 80 : 140
                #expect(line.text.el.count <= limit, "\(name): \(line.text.el)")
                #expect(line.text.en.count <= limit, "\(name): \(line.text.en)")
            }
        }
    }

    @Test("Given the bundled script, when reading its sources, then each is a card of the Swamp, and both endings have one")
    func sources() async throws {
        let script = try await BundledSwampScriptRepository().fetchScript()
        let catalog = try await BundledContentRepository().fetchCatalog()
        let cards = Set(
            catalog.quests.filter { $0.worldID == SwampNight.worldID }.map(\.id)
                + catalog.bosses.filter { $0.worldID == SwampNight.worldID }.map(\.id)
        )

        for (name, lines) in script.pools {
            for source in lines.compactMap(\.sourceCardID) { #expect(cards.contains(source), "\(name): \(source)") }
        }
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

    @Test("Given a script with an empty pool or a blank language, when validating, then the pool is named")
    func invalid() {
        let line = SwampLine(text: LocalizedText(el: "Ν", en: "N"))
        func script(drowsy: [SwampLine]) -> SwampScript {
            let reactions = SwampScript.Reactions(during: [line], tried: [line], answer: [line])
            return SwampScript(
                opening: [line], comforts: Dictionary(uniqueKeysWithValues: Comfort.allCases.map { ($0, reactions) }),
                holding: [line], gently: [line], awake: [line], drowsy: drowsy, foundEndings: [line],
                unfoundEndings: [line]
            )
        }
        #expect(throws: Never.self) { try BundledSwampScriptRepository.validate(script(drowsy: [line])) }
        for drowsy in [[], [SwampLine(text: LocalizedText(el: "Ν", en: " "))]] {
            #expect(throws: ContentDataError.emptyText(itemID: "drowsy")) {
                try BundledSwampScriptRepository.validate(script(drowsy: drowsy))
            }
        }
    }

    @Test("Given a bundle without the script, when fetching, then it throws")
    func missing() async {
        let repository = BundledSwampScriptRepository(dataSource: JSONResourceDataSource(bundle: SagaMusic.bundle))
        await #expect(throws: ContentDataError.missingResource("swamp-night")) { try await repository.fetchScript() }
    }
}

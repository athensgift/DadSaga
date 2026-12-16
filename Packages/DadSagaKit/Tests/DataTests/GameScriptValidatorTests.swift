@testable import Data
import Domain
import Testing

@Suite("GameScriptValidator")
struct GameScriptValidatorTests {
    private let line = GameLine(text: LocalizedText(el: "Ν", en: "N"))

    @Test("Given pools that all have lines in both languages, when validating, then nothing is thrown")
    func valid() {
        #expect(throws: Never.self) { try GameScriptValidator.validate([("opening", [line]), ("closing", [line, line])]) }
    }

    @Test("Given an empty pool or a line blank in a language, when validating, then the pool is named", arguments: [
        [], [GameLine(text: LocalizedText(el: "Ν", en: " "))], [GameLine(text: LocalizedText(el: "\n", en: "N"))]
    ])
    func invalid(lines: [GameLine]) {
        #expect(throws: ContentDataError.emptyText(itemID: "closing")) {
            try GameScriptValidator.validate([("opening", [line]), ("closing", lines)])
        }
    }
}

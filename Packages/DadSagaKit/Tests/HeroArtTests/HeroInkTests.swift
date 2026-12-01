import ContractTestSupport
import Foundation
@testable import HeroArt
import Testing

/// `HeroInk` names the tokens of `design-tokens.json`'s `heroInk`, which Android generates `DSHeroInk` from: the
/// golden names a hero colour by that name (ADR-0093 §3).
private struct Tokens: Decodable {
    struct Pair: Decodable, Equatable {
        let light: String
        let dark: String
    }

    let heroInk: [String: Pair]
}

struct HeroInkTests {
    @Test("Given the token file, when reading its hero inks, then they are exactly HeroInk's names and colours")
    func heroInkIsTheTokenFile() throws {
        let data = try Data(contentsOf: Contract.directory().appending(path: "design-tokens.json"))
        let tokens = try JSONDecoder().decode(Tokens.self, from: data).heroInk
        let inks = try Dictionary(uniqueKeysWithValues: HeroInk.allCases.map { ink in
            try (ink.rawValue, Tokens.Pair(
                light: ContractValues.colorText(ink.pair.light), dark: ContractValues.colorText(ink.pair.dark)
            ))
        })
        #expect(inks == tokens)
    }
}

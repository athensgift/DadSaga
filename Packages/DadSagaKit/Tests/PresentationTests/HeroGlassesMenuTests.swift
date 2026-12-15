import Application
import Domain
import Foundation
@testable import HeroArt
@testable import Presentation
import Testing

/// The glasses menu of "Your hero", which depends on the hero (ADR-0131 §8).
@MainActor
@Suite("The glasses menu")
struct HeroGlassesMenuTests {
    let update = SpyUpdateHero()

    /// The page of a dad with `glasses` on `hero`, a hero of the content by its look's name.
    func makeSUT(_ hero: String, _ glasses: DadAppearance.Glasses) async -> HeroSettingsViewModel {
        let text = LocalizedText(el: "x", en: "x")
        let looks = ["hero", "cool", "strong", "smart", "chef", "fixer"]
        let sut = HeroSettingsViewModel(
            getHeroChoice: StubGetHeroChoice(choice: HeroChoice(
                heroClasses: looks.enumerated().map {
                    HeroClass(id: "h-\($1)", order: $0, title: text, tagline: text, look: $1)
                },
                heroClassID: "h-\(hero)",
                skinTone: .mediumDark,
                appearance: DadAppearance(hair: .curly, hairColor: .black, beard: .full, glasses: glasses),
                lookOptions: HeroSettingsViewModelTests.options
            )),
            updateHero: update,
            locale: Locale(identifier: "el_GR")
        )
        await sut.onAppear()
        return sut
    }

    func glassesRow(_ sut: HeroSettingsViewModel) throws -> AppearanceRow {
        try #require(sut.looks?.rows.first { $0.id == "glasses" })
    }

    @Test("Given each hero, when opening the glasses menu, then only Smart and Cool Dad offer the hero's own",
          arguments: [
              ("smart", true), ("cool", true), ("hero", false), ("strong", false), ("chef", false), ("fixer", false)
          ])
    func herosOwnOnlyWhereHeHasAPair(hero: String, hasOwn: Bool) async throws {
        let row = try await glassesRow(makeSUT(hero, .heros))

        #expect(row.options.map(\.id) == (hasOwn ? ["hero"] : []) + ["none", "round", "square"])
    }

    @Test("Given each stored choice, when opening the menu, then it marks what the hero is drawn with",
          arguments: [
              (DadAppearance.Glasses.heros, "hero", "none"), (.roundUnderHeros, "hero", "round"), (.off, "none", "none"),
              (.round, "round", "round"), (.square, "square", "square")
          ])
    func marksWhatIsDrawn(glasses: DadAppearance.Glasses, withOwn: String, without: String) async throws {
        for hero in ["smart", "cool"] {
            #expect(try await glassesRow(makeSUT(hero, glasses)).selectedID == withOwn, "\(hero)")
        }
        for hero in ["hero", "strong", "chef", "fixer"] {
            #expect(try await glassesRow(makeSUT(hero, glasses)).selectedID == without, "\(hero)")
        }
    }

    /// 1.0's values show under a name whose own value is another: choosing it again isn't a choice (ADR-0131 §8).
    @Test("Given any stored glasses on any hero, when picking what is already marked, then nothing is stored")
    func markedStoresNothing() async throws {
        for hero in ["hero", "cool", "strong", "smart", "chef", "fixer"] {
            for glasses in DadAppearance.Glasses.allCases {
                let sut = await makeSUT(hero, glasses)
                let before = sut.appearance
                await sut.selectOption(rowID: "glasses", optionID: try glassesRow(sut).selectedID)
                #expect(sut.appearance == before, "\(hero) \(glasses)")
            }
        }
        #expect(await update.edits.isEmpty)
    }

    @Test("Given 1.0's Smart Dad, when he changes his beard, then he keeps his pair; when he picks none, then it is off")
    func smartDadTakesHisGlassesOff() async throws {
        let sut = await makeSUT("smart", .heros)

        await sut.selectOption(rowID: "beard", optionID: "goatee")
        #expect(sut.appearance.glasses == .heros)

        await sut.selectOption(rowID: "glasses", optionID: "none")

        #expect(sut.appearance.glasses == .off)
        #expect(try glassesRow(sut).selectedID == "none")
        #expect(await update.edits == [HeroEdit(beard: .goatee), HeroEdit(glasses: .off)])
    }

    @Test("Given Strong Dad with 1.0's glasses, when he becomes Smart Dad, then the menu offers and marks the hero's own")
    func menuFollowsTheHero() async throws {
        let sut = await makeSUT("strong", .heros)
        #expect(try glassesRow(sut).selectedID == "none")

        await sut.selectHero(id: "h-smart")

        #expect(try glassesRow(sut).selectedID == "hero")
        #expect(try glassesRow(sut).options.first?.id == "hero")
        #expect(await update.edits == [HeroEdit(heroClassID: "h-smart")])
    }

    @Test("Given Strong Dad, when asked for the hero's own, which his menu doesn't offer, then nothing is stored")
    func notOfferedIsIgnored() async {
        let sut = await makeSUT("strong", .square)

        await sut.selectOption(rowID: "glasses", optionID: "hero")

        #expect(sut.appearance.glasses == .square)
        #expect(await update.edits.isEmpty)
    }

    @Test("Given each hero, when asked whether he has glasses of his own, then the answer is what HeroArt draws on him",
          arguments: [HeroLook.hero, .cool, .strong, .smart, .chef, .fixer])
    func agreesWithHeroArt(look: HeroLook) {
        #expect(look.hasOwnGlasses == (look.avatarStyle.wornGlasses(.heros) != .none))
    }
}

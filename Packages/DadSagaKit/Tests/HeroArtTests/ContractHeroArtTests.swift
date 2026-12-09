import ContractTestSupport
import Foundation
import Testing

/// Records `contract/hero-art/` (ADR-0093 §4), which Android's `:heroart` replays: the dad's description over 13
/// figures, the children's over 10, the wardrobe's eight icons, the custom shapes' paths, and HeroArt's own colours.
/// One writing test per file.
@Suite("Contract hero art", .serialized)
@MainActor
struct ContractHeroArtTests {
    @Test("Given the 13 figures, when described, then the description is the one recorded")
    func recordedDad() throws {
        try Contract.check(DadContract(HeroArtCases.figures), at: "hero-art/geometry/dad.json")
    }

    @Test("Given the 10 children, when described, then the description is the one recorded")
    func recordedChildren() throws {
        try Contract.check(ChildrenContract(HeroArtCases.children), at: "hero-art/geometry/children.json")
    }

    @Test("Given the eight items, when drawn as the wardrobe's icons, then the description is the one recorded")
    func recordedItems() throws {
        try Contract.check(ItemsContract(HeroArtCases.items), at: "hero-art/geometry/items.json")
    }

    @Test("Given the custom shapes in two rectangles each, when made into paths, then the paths are the ones recorded")
    func recordedShapes() throws {
        try Contract.check(ShapesContract(HeroArtCases.shapes), at: "hero-art/geometry/shapes.json")
    }

    @Test("Given HeroArt's own colours, when listed, then they are the ones recorded")
    func recordedPalette() throws {
        try Contract.check(PaletteContract(), at: "hero-art/palette.json")
    }

    @Test("Given a number that isn't finite, when written as decimal text, then it is refused", arguments: [
        Double.nan, .infinity, -.infinity
    ])
    func decimalTextRefusesNonFinite(_ value: Double) {
        #expect(throws: ContractValueError.self) { try ContractValues.decimalText(value) }
    }

    @Test("Given an inexact sum and a negative decimal, when written as decimal text, then the text reads back to the bits",
          arguments: [0.1 + 0.2, -10.35, -0.0])
    func decimalTextRoundTrips(_ value: Double) throws {
        let text = try ContractValues.decimalText(value)
        #expect(Double(text)?.bitPattern == value.bitPattern, "\(text)")
    }

    @Test("Given the figures' names, when listed, then each is unique")
    func figureNamesAreUnique() {
        let names = HeroArtCases.figures.map(\.name) + HeroArtCases.children.map(\.name)
        #expect(Set(names).count == names.count, "\(names)")
    }
}

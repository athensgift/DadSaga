import ContractTestSupport
@testable import DesignSystem
import SwiftUI

/// `contract/design-tokens.json`: DesignSystem's numbers, from which Android's build generates its own (ADR-0086).
/// A new token gets its line here.
struct DesignTokensContract: Encodable, Equatable {
    struct Pair: Encodable, Equatable {
        let light: String
        let dark: String

        init(_ pair: ColorPair) throws {
            light = try ContractValues.colorText(pair.light)
            dark = try ContractValues.colorText(pair.dark)
        }
    }

    struct Tint: Encodable, Equatable {
        let colors: [String: Pair]
        let onTint: Pair
        let washOpacity: String
        let ghostOpacity: String
    }

    struct PhotoLabel: Encodable, Equatable {
        let ground: String
        let groundOpacity: String
        let text: String
    }

    struct FilmInk: Encodable, Equatable {
        let ground: String
        let text: String
        let secondaryText: String
        let legendary: String
        let boss: String
        let scrim: String
        let scrimOpacity: String
        let shadowOpacity: String
    }

    struct FontSpec: Encodable, Equatable {
        let textStyle: String
        let design: String?
        let weight: String?

        init(_ spec: DSFontSpec) throws {
            textStyle = try Self.name(of: spec.style)
            design = try spec.design.map(Self.name(of:))
            weight = try spec.weight.map(Self.name(of:))
        }

        /// iOS's eleven text styles. One not listed, such as visionOS's `extraLargeTitle`, throws.
        private static let textStyles: [Font.TextStyle: String] = [
            .largeTitle: "largeTitle", .title: "title", .title2: "title2", .title3: "title3", .headline: "headline",
            .subheadline: "subheadline", .body: "body", .callout: "callout", .footnote: "footnote",
            .caption: "caption", .caption2: "caption2"
        ]

        private static func name(of style: Font.TextStyle) throws -> String {
            guard let name = textStyles[style] else { throw ContractValueError(text: "\(style)") }
            return name
        }

        private static func name(of design: Font.Design) throws -> String {
            switch design {
            case .default: "default"
            case .serif: "serif"
            case .rounded: "rounded"
            case .monospaced: "monospaced"
            @unknown default: throw ContractValueError(text: "\(design)")
            }
        }

        private static let weights: [(Font.Weight, String)] = [
            (.ultraLight, "ultraLight"), (.thin, "thin"), (.light, "light"), (.regular, "regular"),
            (.medium, "medium"), (.semibold, "semibold"), (.bold, "bold"), (.heavy, "heavy"), (.black, "black")
        ]

        private static func name(of weight: Font.Weight) throws -> String {
            guard let name = weights.first(where: { $0.0 == weight })?.1 else {
                throw ContractValueError(text: "\(weight)")
            }
            return name
        }
    }

    let ground: [String: Pair]
    let text: [String: Pair]
    let tint: Tint
    let heroInk: [String: Pair]
    let photoLabel: PhotoLabel
    let filmInk: FilmInk
    /// `DSFilmLayout`, as bits by name.
    let filmLayout: [String: String]
    let spacing: [String: Int]
    let radius: [String: Int]
    let font: [String: FontSpec]

    static func recorded() throws -> Self {
        try Self(
            ground: pairs(["background": DSGround.background, "surface": DSGround.surface]),
            text: pairs([
                "primary": DSText.primary, "secondary": DSText.secondary,
                "secondaryIncreased": DSText.secondaryIncreased
            ]),
            tint: Tint(
                colors: tintColors,
                onTint: Pair(DSTint.onTint),
                washOpacity: ContractValues.fractionText(DSTint.washOpacity),
                ghostOpacity: ContractValues.fractionText(DSTint.ghostOpacity)
            ),
            heroInk: pairs(heroInk),
            photoLabel: PhotoLabel(
                ground: ContractValues.colorText(DSPhotoLabel.ground),
                groundOpacity: ContractValues.fractionText(DSPhotoLabel.groundOpacity),
                text: ContractValues.colorText(DSPhotoLabel.text)
            ),
            filmInk: FilmInk(
                ground: ContractValues.colorText(DSFilmInk.ground),
                text: ContractValues.colorText(DSFilmInk.text),
                secondaryText: ContractValues.colorText(DSFilmInk.secondaryText),
                legendary: ContractValues.colorText(DSFilmInk.legendary),
                boss: ContractValues.colorText(DSFilmInk.boss),
                scrim: ContractValues.colorText(DSFilmInk.scrim),
                scrimOpacity: ContractValues.fractionText(DSFilmInk.scrimOpacity),
                shadowOpacity: ContractValues.fractionText(DSFilmInk.shadowOpacity)
            ),
            filmLayout: [
                "titleSize": DSFilmLayout.titleSize, "headlineSize": DSFilmLayout.headlineSize,
                "bodySize": DSFilmLayout.bodySize, "captionSize": DSFilmLayout.captionSize,
                "emojiSize": DSFilmLayout.emojiSize, "spacing": DSFilmLayout.spacing,
                "tallTop": DSFilmLayout.tallTop, "tallSide": DSFilmLayout.tallSide,
                "tallBottom": DSFilmLayout.tallBottom, "wideMargin": DSFilmLayout.wideMargin
            ].mapValues(ContractValues.fractionText),
            spacing: points([
                "xxs": DSSpacing.xxs, "xs": DSSpacing.xs, "s": DSSpacing.s, "m": DSSpacing.m, "l": DSSpacing.l,
                "xl": DSSpacing.xl
            ]),
            radius: points(["card": DSRadius.card, "tile": DSRadius.tile]),
            font: fonts.mapValues(FontSpec.init)
        )
    }

    /// The tints by name; their values are `DSTint.all` (checked by `ContractDesignTokensTests`).
    static let tintPairs: [String: ColorPair] = [
        "accent": DSTint.accent, "xp": DSTint.xp, "legendary": DSTint.legendary, "boss": DSTint.boss
    ]

    private static var tintColors: [String: Pair] {
        get throws { try pairs(tintPairs) }
    }

    private static let heroInk: [String: ColorPair] = [
        "gold": DSHeroInk.gold, "orange": DSHeroInk.orange, "blue": DSHeroInk.blue, "beard": DSHeroInk.beard,
        "ink": DSHeroInk.ink, "highlight": DSHeroInk.highlight, "cloth": DSHeroInk.cloth, "steel": DSHeroInk.steel,
        "wood": DSHeroInk.wood, "purple": DSHeroInk.purple, "green": DSHeroInk.green, "teal": DSHeroInk.teal,
        "tealShade": DSHeroInk.tealShade, "chef": DSHeroInk.chef, "chefShade": DSHeroInk.chefShade,
        "blush": DSHeroInk.blush, "steelShade": DSHeroInk.steelShade, "leather": DSHeroInk.leather,
        "navyShade": DSHeroInk.navyShade, "purpleShade": DSHeroInk.purpleShade, "greenShade": DSHeroInk.greenShade,
        "capeShade": DSHeroInk.capeShade
    ]

    private static let fonts: [String: DSFontSpec] = [
        "largeTitle": DSFontSpecs.largeTitle, "title": DSFontSpecs.title, "headline": DSFontSpecs.headline,
        "body": DSFontSpecs.body, "subheadline": DSFontSpecs.subheadline, "caption": DSFontSpecs.caption,
        "symbol": DSFontSpecs.symbol, "tileSymbol": DSFontSpecs.tileSymbol, "smallSymbol": DSFontSpecs.smallSymbol,
        "badge": DSFontSpecs.badge, "emoji": DSFontSpecs.emoji
    ]

    private static func pairs(_ values: [String: ColorPair]) throws -> [String: Pair] {
        try values.mapValues(Pair.init)
    }

    /// Points as whole numbers; one that isn't whole throws, since Android's dp are written as whole numbers too.
    static func points(_ values: [String: CGFloat]) throws -> [String: Int] {
        try values.mapValues { value in
            guard let whole = Int(exactly: value) else { throw ContractValueError(text: "\(value)") }
            return whole
        }
    }
}

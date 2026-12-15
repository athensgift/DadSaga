import DesignSystem
import SwiftUI

/// The dad's own features: hair, its colour, beard and glasses (ADR-0044). `.standard` is how every dad was drawn
/// before he could choose.
public struct HeroFeatures: Equatable, Sendable {
    public enum Hair: Sendable, CaseIterable {
        case short, curly, long, shaved, thinning, afro, braids, bun, ponytail, sidePart, turban
    }

    public enum HairColor: Sendable, CaseIterable { case black, brown, darkBlond, blond, red, grey, saltAndPepper, white }
    public enum Beard: Sendable, CaseIterable { case none, short, full, moustache, goatee, stubble, long }

    /// The dad's choice; what is drawn is `Style.wornGlasses` (ADR-0131 §1).
    public enum Glasses: Sendable, CaseIterable {
        /// What the hero wears: the standard look.
        case heros
        /// 1.0's round pair, under a hero's own shades.
        case roundUnderHeros
        case off, round, square
    }

    public var hair: Hair
    public var hairColor: HairColor
    public var beard: Beard
    public var glasses: Glasses

    public init(hair: Hair = .short, hairColor: HairColor = .brown, beard: Beard = .full, glasses: Glasses = .heros) {
        self.hair = hair
        self.hairColor = hairColor
        self.beard = beard
        self.glasses = glasses
    }

    public static let standard = HeroFeatures()
}

/// What hair is painted with: a colour the dad chooses is one tone or a mix of two (ADR-0131 §7).
enum HairTone: CaseIterable, Sendable {
    case black, brown, darkBlond, blond, red, grey, white

    /// Fixed art colours, like the skin tones: black and brown are the two the avatars always had; the others read on
    /// all five skin tones, white with a grey edge. Recorded in `contract/hero-art/palette.json`.
    var pair: ColorPair {
        switch self {
        case .black: ColorPair(light: 0x2B1E17, dark: 0x3A2A20)
        case .brown: HeroInk.beard.pair
        case .darkBlond: ColorPair(light: 0x8A6838, dark: 0x8E6C3B)
        case .blond: ColorPair(light: 0xC08F45, dark: 0xD0A055)
        case .red: ColorPair(light: 0xA0482A, dark: 0xB5573A)
        case .grey: ColorPair(light: 0x8C8C92, dark: 0xA3A3A9)
        case .white: ColorPair(light: 0xF1F1F3, dark: 0xF4F4F6)
        }
    }

    private static let colors = Dictionary(uniqueKeysWithValues: allCases.map { ($0, Color($0.pair)) })

    /// Made once per tone, so a frame's colour compares equal to the last.
    var color: Color { Self.colors[self] ?? Color(pair) }
}

/// Where each tone of a hair colour goes.
struct HairTones: Equatable, Sendable {
    /// The hair and the quiff.
    var hair: HairTone
    /// The hair at the temples.
    var temple: HairTone
    var brow: HairTone
    var beard: HairTone
    /// Hair that is only a shadow: a shaved head, stubble.
    var shadow: HairTone
    /// Strands over the hair, and over the beard.
    var hairStrand: HairTone?
    var beardStrand: HairTone?
    /// A thin edge around hair and beard that wouldn't stand out from the skin.
    var edge: HairTone?

    /// One tone throughout.
    init(_ tone: HairTone) {
        hair = tone
        temple = tone
        brow = tone
        beard = tone
        shadow = tone
    }
}

extension HeroFeatures.HairColor {
    var tones: HairTones {
        switch self {
        case .black: return HairTones(.black)
        case .brown: return HairTones(.brown)
        case .darkBlond: return HairTones(.darkBlond)
        case .blond: return HairTones(.blond)
        case .red: return HairTones(.red)
        case .grey: return HairTones(.grey)
        case .saltAndPepper:
            var tones = HairTones(.grey)
            tones.hair = .black
            tones.brow = .black
            tones.hairStrand = .grey
            tones.beardStrand = .black
            return tones
        case .white:
            var tones = HairTones(.white)
            tones.brow = .grey
            tones.shadow = .grey
            tones.edge = .grey
            return tones
        }
    }
}

/// The glasses drawn, once the hero and the dad's choice have met.
enum WornGlasses: Sendable { case none, shades, round, square }

extension HeroAvatar.Style {
    /// What the dad chose wins over the hero's own pair (ADR-0131 §1). 1.0's two values keep 1.0's drawing: Smart Dad's
    /// round pair, and Cool Dad's shades over any other.
    func wornGlasses(_ choice: HeroFeatures.Glasses) -> WornGlasses {
        switch (choice, self) {
        case (.off, _): .none
        case (.round, _): .round
        case (.square, _): .square
        case (.heros, .cool), (.roundUnderHeros, .cool): .shades
        case (.heros, .smart), (.roundUnderHeros, _): .round
        case (.heros, _): .none
        }
    }
}

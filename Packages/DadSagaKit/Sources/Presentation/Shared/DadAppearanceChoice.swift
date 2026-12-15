import Domain

/// The dad's look as the screens draw it (ADR-0044): the display side of `DadAppearance`, as `SkinToneChoice` is of
/// `SkinTone`.
public struct DadAppearanceChoice: Equatable, Sendable {
    public enum Hair: Sendable {
        case short, curly, long, shaved, thinning, afro, braids, bun, ponytail, sidePart, turban
    }

    public enum HairColor: Sendable { case black, brown, darkBlond, blond, red, grey, saltAndPepper, white }
    public enum Beard: Sendable { case none, short, full, moustache, goatee, stubble, long }
    /// Named as `DadAppearance.Glasses`: the hero's own, 1.0's round pair under them, or the dad's choice.
    public enum Glasses: Sendable { case heros, roundUnderHeros, off, round, square }

    public var hair: Hair
    public var hairColor: HairColor
    public var beard: Beard
    public var glasses: Glasses

    public static let standard = DadAppearanceChoice(DadAppearance())
}

extension DadAppearanceChoice {
    init(_ look: DadAppearance) {
        hair = Hair(look.hair)
        hairColor = HairColor(look.hairColor)
        beard = Beard(look.beard)
        glasses = Glasses(look.glasses)
    }
}

private extension DadAppearanceChoice.Hair {
    // swiftlint:disable:next cyclomatic_complexity
    init(_ hair: DadAppearance.Hair) {
        switch hair {
        case .short: self = .short
        case .curly: self = .curly
        case .long: self = .long
        case .shaved: self = .shaved
        case .thinning: self = .thinning
        case .afro: self = .afro
        case .braids: self = .braids
        case .bun: self = .bun
        case .ponytail: self = .ponytail
        case .sidePart: self = .sidePart
        case .turban: self = .turban
        }
    }
}

private extension DadAppearanceChoice.HairColor {
    init(_ color: DadAppearance.HairColor) {
        switch color {
        case .black: self = .black
        case .brown: self = .brown
        case .darkBlond: self = .darkBlond
        case .blond: self = .blond
        case .red: self = .red
        case .grey: self = .grey
        case .saltAndPepper: self = .saltAndPepper
        case .white: self = .white
        }
    }
}

private extension DadAppearanceChoice.Beard {
    init(_ beard: DadAppearance.Beard) {
        switch beard {
        case .none: self = .none
        case .short: self = .short
        case .full: self = .full
        case .moustache: self = .moustache
        case .goatee: self = .goatee
        case .stubble: self = .stubble
        case .long: self = .long
        }
    }
}

private extension DadAppearanceChoice.Glasses {
    init(_ glasses: DadAppearance.Glasses) {
        switch glasses {
        case .heros: self = .heros
        case .roundUnderHeros: self = .roundUnderHeros
        case .off: self = .off
        case .round: self = .round
        case .square: self = .square
        }
    }
}

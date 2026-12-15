import Foundation

/// How the dad himself looks: his hair, its colour, his beard and his glasses (ADR-0044). Free to change at any time;
/// never earned, locked or celebrated (ADR-0006).
public struct DadAppearance: Hashable, Sendable {
    public enum Hair: String, CaseIterable, Hashable, Sendable {
        case short, curly, long, shaved, thinning, afro, braids, bun, ponytail, sidePart, turban
    }

    public enum HairColor: String, CaseIterable, Hashable, Sendable {
        case black, brown, darkBlond, blond, red, grey, saltAndPepper, white
    }

    public enum Beard: String, CaseIterable, Hashable, Sendable {
        case none, short, full, moustache, goatee, stubble, long
    }

    /// The stored values `none` and `round` are 1.0's, and keep what 1.0 drew for them (ADR-0131 §1). No case is named
    /// `none`: in an optional, `.none` would be nil.
    public enum Glasses: String, CaseIterable, Hashable, Sendable {
        /// What the hero wears: Smart Dad's round pair, Cool Dad's shades, nothing on the others. The standard look.
        case heros = "none"
        /// 1.0's round pair, which Cool Dad's shades stay over.
        case roundUnderHeros = "round"
        /// None, on every hero.
        case off
        /// Round, in place of the hero's own.
        case round = "roundFrames"
        /// Square, in place of the hero's own.
        case square
    }

    /// One of the four choices, named as the content names it.
    public enum Part: String, CaseIterable, Hashable, Sendable { case hair, hairColor, beard, glasses }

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

    /// How every dad was drawn before he could choose: short hair, a full beard, his hero's glasses, and hair brown for
    /// the three lighter skin tones and black for the two deeper ones.
    public static func standard(for skinTone: SkinTone) -> DadAppearance {
        switch skinTone {
        case .light, .mediumLight, .medium: DadAppearance(hairColor: .brown)
        case .mediumDark, .dark: DadAppearance(hairColor: .black)
        }
    }

    /// This look on a dad whose skin tone changes from `old` to `new`: a hair colour that is still the old tone's
    /// standard one follows the tone, as it did before the dad could choose; one he chose stays (ADR-0044 §1).
    public func changingSkinTone(from old: SkinTone, to new: SkinTone) -> DadAppearance {
        guard hairColor == Self.standard(for: old).hairColor else { return self }
        var look = self
        look.hairColor = Self.standard(for: new).hairColor
        return look
    }

    /// Every option of `part`. The content must list exactly these, in an order of its own.
    public static func optionIDs(for part: Part) -> [String] {
        switch part {
        case .hair: Hair.allCases.map(\.rawValue)
        case .hairColor: HairColor.allCases.map(\.rawValue)
        case .beard: Beard.allCases.map(\.rawValue)
        case .glasses: Glasses.allCases.filter { $0 != .roundUnderHeros }.map(\.optionID)
        }
    }

    /// The option chosen for `part`.
    public func optionID(for part: Part) -> String {
        switch part {
        case .hair: hair.rawValue
        case .hairColor: hairColor.rawValue
        case .beard: beard.rawValue
        case .glasses: glasses.optionID
        }
    }

    /// This look with option `id` for `part`, or `nil` when `part` has no such option.
    public func choosing(_ id: String, for part: Part) -> DadAppearance? {
        var look = self
        switch part {
        case .hair: guard let value = Hair(rawValue: id) else { return nil }; look.hair = value
        case .hairColor: guard let value = HairColor(rawValue: id) else { return nil }; look.hairColor = value
        case .beard: guard let value = Beard(rawValue: id) else { return nil }; look.beard = value
        case .glasses: guard let value = Glasses(optionID: id) else { return nil }; look.glasses = value
        }
        return look
    }
}

/// The glasses' options are not their stored values: 1.0's `none` and `round` mean other choices in the store than in
/// the menu (ADR-0131 §1).
private extension DadAppearance.Glasses {
    /// 1.0's round pair has the round one's name.
    var optionID: String {
        switch self {
        case .heros: "hero"
        case .off: "none"
        case .round, .roundUnderHeros: "round"
        case .square: "square"
        }
    }

    /// Never `roundUnderHeros`, which is read and not chosen again.
    init?(optionID: String) {
        switch optionID {
        case "hero": self = .heros
        case "none": self = .off
        case "round": self = .round
        case "square": self = .square
        default: return nil
        }
    }
}

import Domain

/// A child's look as the screens draw it and the family form holds it: the display side of `ChildLook` (ADR-0131 §2).
/// Each part is the dad's choice; `nil` is "not chosen".
public struct ChildLookChoice: Equatable, Sendable {
    public enum Hair: Sendable { case little, short, curly, afro, long, ponytail, pigtails, braids }
    public enum HairColor: Sendable { case black, brown, darkBlond, blond, red }
    /// `off` is the dad's choice of none.
    public enum Accessory: Sendable { case off, bow, clip, headband }
    public enum Glasses: Sendable { case round, square }

    public var hair: Hair?
    public var hairColor: HairColor?
    public var accessory: Accessory?
    public var glasses: Glasses?

    /// Nothing chosen.
    public static let standard = ChildLookChoice(ChildLook())
}

extension ChildLookChoice {
    init(_ look: ChildLook) {
        hair = look.hair.map(Hair.init)
        hairColor = look.hairColor.map(HairColor.init)
        accessory = look.accessory.map(Accessory.init)
        glasses = look.glasses.map(Glasses.init)
    }

    var domain: ChildLook {
        ChildLook(hair: hair?.domain, hairColor: hairColor?.domain, accessory: accessory?.domain, glasses: glasses?.domain)
    }
}

private extension ChildLookChoice.Hair {
    init(_ hair: ChildLook.Hair) {
        switch hair {
        case .little: self = .little
        case .short: self = .short
        case .curly: self = .curly
        case .afro: self = .afro
        case .long: self = .long
        case .ponytail: self = .ponytail
        case .pigtails: self = .pigtails
        case .braids: self = .braids
        }
    }

    var domain: ChildLook.Hair {
        switch self {
        case .little: .little
        case .short: .short
        case .curly: .curly
        case .afro: .afro
        case .long: .long
        case .ponytail: .ponytail
        case .pigtails: .pigtails
        case .braids: .braids
        }
    }
}

private extension ChildLookChoice.HairColor {
    init(_ color: ChildLook.HairColor) {
        switch color {
        case .black: self = .black
        case .brown: self = .brown
        case .darkBlond: self = .darkBlond
        case .blond: self = .blond
        case .red: self = .red
        }
    }

    var domain: ChildLook.HairColor {
        switch self {
        case .black: .black
        case .brown: .brown
        case .darkBlond: .darkBlond
        case .blond: .blond
        case .red: .red
        }
    }
}

private extension ChildLookChoice.Accessory {
    init(_ accessory: ChildLook.Accessory) {
        switch accessory {
        case .off: self = .off
        case .bow: self = .bow
        case .clip: self = .clip
        case .headband: self = .headband
        }
    }

    var domain: ChildLook.Accessory {
        switch self {
        case .off: .off
        case .bow: .bow
        case .clip: .clip
        case .headband: .headband
        }
    }
}

private extension ChildLookChoice.Glasses {
    init(_ glasses: ChildLook.Glasses) {
        switch glasses {
        case .round: self = .round
        case .square: self = .square
        }
    }

    var domain: ChildLook.Glasses {
        switch self {
        case .round: .round
        case .square: .square
        }
    }
}

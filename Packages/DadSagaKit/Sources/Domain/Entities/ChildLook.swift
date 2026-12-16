import Foundation

/// How a child looks, as the dad chose it (ADR-0131 §2). Each part stands alone; `nil` is "not chosen", which draws the
/// standard for the child's age, gender and skin tone. Free to change at any time, for every child alike; never earned,
/// and nothing suggests changing it as the child grows (ADR-0006).
public struct ChildLook: Hashable, Sendable {
    public enum Hair: String, CaseIterable, Hashable, Sendable {
        /// Little or none.
        case little
        case short, curly, afro, long, ponytail, pigtails, braids
    }

    public enum HairColor: String, CaseIterable, Hashable, Sendable { case black, brown, darkBlond, blond, red }

    /// What the hair wears.
    public enum Accessory: String, CaseIterable, Hashable, Sendable {
        /// None, by the dad's choice: `nil` is the standard one for the child's age and gender. Not named `none`, which
        /// in an optional would be nil.
        case off = "none"
        case bow, clip, headband
    }

    /// No case for none: a child wears no glasses until the dad chooses a pair.
    public enum Glasses: String, CaseIterable, Hashable, Sendable { case round, square }

    /// One of the four choices, named as the content names it.
    public enum Part: String, CaseIterable, Hashable, Sendable {
        case hair = "childHair"
        case hairColor = "childHairColor"
        case accessory = "childAccessory"
        case glasses = "childGlasses"
    }

    public var hair: Hair?
    public var hairColor: HairColor?
    public var accessory: Accessory?
    public var glasses: Glasses?

    public init(hair: Hair? = nil, hairColor: HairColor? = nil, accessory: Accessory? = nil, glasses: Glasses? = nil) {
        self.hair = hair
        self.hairColor = hairColor
        self.accessory = accessory
        self.glasses = glasses
    }

    /// Every option of `part`, for a child of any age. The content must list exactly these, in an order of its own.
    /// "Not chosen" is the app's word and no option, but for the glasses, whose "none" it is.
    public static func optionIDs(for part: Part) -> [String] {
        switch part {
        case .hair: Hair.allCases.map(\.rawValue)
        case .hairColor: HairColor.allCases.map(\.rawValue)
        case .accessory: Accessory.allCases.map(\.rawValue)
        case .glasses: [noGlasses] + Glasses.allCases.map(\.rawValue)
        }
    }

    /// The option chosen for `part`; `nil` when it isn't chosen, but for the glasses, whose "none" that is.
    public func optionID(for part: Part) -> String? {
        switch part {
        case .hair: hair?.rawValue
        case .hairColor: hairColor?.rawValue
        case .accessory: accessory?.rawValue
        case .glasses: glasses?.rawValue ?? Self.noGlasses
        }
    }

    /// This look with option `id` for `part`, or with the part not chosen when `id` is `nil`. The result is `nil` when
    /// `part` has no such option.
    public func choosing(_ id: String?, for part: Part) -> ChildLook? {
        if let id, !Self.optionIDs(for: part).contains(id) { return nil }
        var look = self
        switch part {
        case .hair: look.hair = id.flatMap(Hair.init)
        case .hairColor: look.hairColor = id.flatMap(HairColor.init)
        case .accessory: look.accessory = id.flatMap(Accessory.init)
        case .glasses: look.glasses = id.flatMap(Glasses.init)
        }
        return look
    }

    /// The glasses' "none", stored as no value.
    private static let noGlasses = "none"
}

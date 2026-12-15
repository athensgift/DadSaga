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
}

import DesignSystem

/// A child's own look (ADR-0131 §2): each part is the dad's choice, or `nil`, which draws the standard for the child's
/// age and gender.
public struct ChildFeatures: Equatable, Sendable {
    public enum Hair: Sendable, CaseIterable {
        /// Little or none.
        case little
        case short, curly, afro, long, ponytail, pigtails, braids

        /// The styles a baby can wear; with another he is drawn with `short`.
        static let ofABaby: [Self] = [.little, .short, .curly]

        /// What a child wears until the dad chooses, by age and gender.
        static func standard(_ stage: ChildAvatar.Stage, _ gender: ChildAvatar.Gender) -> Self {
            switch (stage, gender) {
            case (.baby, _): .little
            case (_, .boy): .short
            case (.toddler, .girl), (.preschooler, .girl): .pigtails
            case (.kid, .girl): .ponytail
            }
        }
    }

    public enum HairColor: Sendable, CaseIterable { case black, brown, darkBlond, blond, red }

    /// `off` is the dad's choice of none.
    public enum Accessory: Sendable, CaseIterable { case off, bow, clip, headband }

    public enum Glasses: Sendable, CaseIterable { case round, square }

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

    /// Nothing chosen.
    public static let standard = ChildFeatures()
}

extension ChildFeatures.HairColor {
    var tone: HairTone {
        switch self {
        case .black: .black
        case .brown: .brown
        case .darkBlond: .darkBlond
        case .blond: .blond
        case .red: .red
        }
    }
}

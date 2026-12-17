import DesignSystem

/// Who is in the Kingdom of Why's night (ADR-0146 §1): the child, with the look it has everywhere.
public struct WhyCast: Equatable, Sendable {
    let childGender: ChildAvatar.Gender
    let childSkin: AvatarSkin
    let childFeatures: ChildFeatures

    /// Every child of this game has the preschooler's body: the world starts at 42 months, and an older one is in bed.
    public init(childGender: ChildAvatar.Gender, childSkin: AvatarSkin, childFeatures: ChildFeatures = .standard) {
        self.childGender = childGender
        self.childSkin = childSkin
        self.childFeatures = childFeatures
    }
}

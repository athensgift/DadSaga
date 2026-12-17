import DesignSystem

/// Who is in the Kingdom of Why's night (ADR-0144 §1): the dad's own hero and the child, with the look each has everywhere.
public struct WhyCast: Equatable, Sendable {
    let dad: GameDad
    let childGender: ChildAvatar.Gender
    let childSkin: AvatarSkin
    let childFeatures: ChildFeatures

    /// Every child of this game has the preschooler's body: the world starts at 42 months, and an older one is in bed.
    public init(dad: GameDad, childGender: ChildAvatar.Gender, childSkin: AvatarSkin, childFeatures: ChildFeatures = .standard) {
        self.dad = dad
        self.childGender = childGender
        self.childSkin = childSkin
        // Glasses stay on, to see with. What is in its hair is off for the night.
        var features = childFeatures
        features.accessory = .off
        self.childFeatures = features
    }
}

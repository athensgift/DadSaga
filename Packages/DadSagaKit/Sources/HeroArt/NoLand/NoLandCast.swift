import DesignSystem

/// Who is in the rainy day (ADR-0143 §1): the dad's own hero and the child, with the look each has everywhere.
public struct NoLandCast: Equatable, Sendable {
    let dad: GameDad
    /// A toddler's or a preschooler's, as on home. An older one's dad finds the game on the map: drawn as a preschooler.
    let childStage: ChildAvatar.Stage
    let childGender: ChildAvatar.Gender
    let childSkin: AvatarSkin
    let childFeatures: ChildFeatures

    public init(
        dad: GameDad, childStage: ChildAvatar.Stage, childGender: ChildAvatar.Gender, childSkin: AvatarSkin,
        childFeatures: ChildFeatures = .standard
    ) {
        self.dad = dad
        self.childStage = [.baby, .toddler].contains(childStage) ? .toddler : .preschooler
        self.childGender = childGender
        self.childSkin = childSkin
        self.childFeatures = childFeatures
    }
}

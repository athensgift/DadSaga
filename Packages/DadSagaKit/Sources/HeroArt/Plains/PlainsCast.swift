import DesignSystem

/// Who is in the Plains' morning (ADR-0140 §1): the dad's own hero and the child, with the look each has everywhere.
public struct PlainsCast: Equatable, Sendable {
    let dad: GameDad
    /// Its head and clothes are a baby's or a toddler's. An older one's dad finds the game on the map: drawn as a toddler.
    let childStage: ChildAvatar.Stage
    let childGender: ChildAvatar.Gender
    let childSkin: AvatarSkin
    let childFeatures: ChildFeatures

    public init(
        dad: GameDad, childStage: ChildAvatar.Stage, childGender: ChildAvatar.Gender, childSkin: AvatarSkin,
        childFeatures: ChildFeatures = .standard
    ) {
        self.dad = dad
        self.childStage = childStage == .baby ? .baby : .toddler
        self.childGender = childGender
        self.childSkin = childSkin
        self.childFeatures = childFeatures
    }
}

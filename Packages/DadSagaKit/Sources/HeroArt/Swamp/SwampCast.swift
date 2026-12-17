import DesignSystem

/// Who is in the Swamp's night (ADR-0146 §1): the dad's own hero, and the child drawn as a baby.
public struct SwampCast: Equatable, Sendable {
    let dad: GameDad
    let childGender: ChildAvatar.Gender
    let childSkin: AvatarSkin
    let childFeatures: ChildFeatures

    public init(
        dad: GameDad, childGender: ChildAvatar.Gender, childSkin: AvatarSkin, childFeatures: ChildFeatures = .standard
    ) {
        self.dad = dad
        self.childGender = childGender
        self.childSkin = childSkin
        self.childFeatures = childFeatures
    }
}

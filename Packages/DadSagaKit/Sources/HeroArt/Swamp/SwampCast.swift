import DesignSystem

/// Who is in the Swamp's night (ADR-0133 §4): the dad's own hero, and the child drawn as a baby.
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

/// How the baby is, on its face.
public enum SwampBabyMood: CaseIterable, Hashable, Sendable {
    case crying, sobbing, sniffling, awake, drowsy, asleep

    /// The dad's face follows the baby's: while it cries hard his brows rise.
    var worriesDad: Bool { self == .crying || self == .sobbing }
}

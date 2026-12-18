import DesignSystem

/// Who is in the Plains' morning (ADR-0146 §1): the child, with the look it has everywhere.
public struct PlainsCast: Equatable, Sendable {
    /// Its head and clothes: always a baby's, the one who crawls.
    let childStage = ChildAvatar.Stage.baby
    let childGender: ChildAvatar.Gender
    let childSkin: AvatarSkin
    let childFeatures: ChildFeatures

    public init(childGender: ChildAvatar.Gender, childSkin: AvatarSkin, childFeatures: ChildFeatures = .standard) {
        self.childGender = childGender
        self.childSkin = childSkin
        self.childFeatures = childFeatures
    }
}

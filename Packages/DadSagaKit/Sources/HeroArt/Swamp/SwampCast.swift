import DesignSystem

/// Who is in the Swamp's night (ADR-0133 §4): the dad's own hero, and the child drawn as a baby.
public struct SwampCast: Equatable, Sendable {
    let style: HeroAvatar.Style
    let skin: AvatarSkin
    let features: HeroFeatures
    let equipment: HeroEquipment
    let childGender: ChildAvatar.Gender
    let childSkin: AvatarSkin
    let childFeatures: ChildFeatures

    public init(
        style: HeroAvatar.Style, skin: AvatarSkin, features: HeroFeatures, items: [HeroItem] = [], medals: Int = 0,
        childGender: ChildAvatar.Gender, childSkin: AvatarSkin, childFeatures: ChildFeatures = .standard
    ) {
        self.style = style
        self.skin = skin
        self.features = features
        equipment = HeroEquipment(items: items, medals: medals)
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

extension ArtNode {
    /// The same tree with the node at `path` changed: the names from this node's children down, since a hero's gear has
    /// parts of the same names. A path that isn't there changes nothing: `SwampArtTests` checks that each one the Swamp
    /// relies on is drawn for every hero and child.
    func replacing(_ path: [String], _ change: (ArtNode) -> ArtNode) -> ArtNode {
        guard let next = path.first else { return change(self) }
        guard case .group(let children) = content else { return self }
        var node = self
        node.content = .group(children.map { child in
            child.part == next ? child.replacing(Array(path.dropFirst()), change) : child
        })
        return node
    }
}

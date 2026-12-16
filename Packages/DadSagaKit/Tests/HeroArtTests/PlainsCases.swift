@testable import HeroArt

/// Who the Plains' art tests draw.
enum PlainsCases {
    struct Child {
        let stage: ChildAvatar.Stage
        let gender: ChildAvatar.Gender
        let features: ChildFeatures
    }

    /// Every look a child can have, as a baby and as a toddler.
    static let children: [Child] = {
        let looks: [ChildFeatures] = [.standard]
            + ChildFeatures.Hair.allCases.map { ChildFeatures(hair: $0) }
            + ChildFeatures.Accessory.allCases.map { ChildFeatures(accessory: $0) }
            + ChildFeatures.Glasses.allCases.map { ChildFeatures(glasses: $0) }
        return [ChildAvatar.Stage.baby, .toddler].flatMap { stage in
            ChildAvatar.Gender.allCases.flatMap { gender in looks.map { Child(stage: stage, gender: gender, features: $0) } }
        }
    }()

    /// Every hero with every look and all he can carry, each with another child.
    static let casts: [PlainsCast] = GameArtTests.dads.enumerated().map { index, dad in
        let child = children[index % children.count]
        return PlainsCast(
            dad: dad, childStage: child.stage, childGender: child.gender,
            childSkin: AvatarSkin.allCases[(index + 2) % AvatarSkin.allCases.count], childFeatures: child.features
        )
    }

    /// One dad with every child.
    static let families: [PlainsCast] = children.enumerated().map { index, child in
        PlainsCast(
            dad: GameArtTests.dads[index], childStage: child.stage, childGender: child.gender,
            childSkin: AvatarSkin.allCases[index % AvatarSkin.allCases.count], childFeatures: child.features
        )
    }
}

func parts(of node: ArtNode) -> [String] { node.all.map(\.part) }

func distance(_ one: ArtVector, _ other: ArtVector) -> Double {
    ((one.x - other.x) * (one.x - other.x) + (one.y - other.y) * (one.y - other.y)).squareRoot()
}

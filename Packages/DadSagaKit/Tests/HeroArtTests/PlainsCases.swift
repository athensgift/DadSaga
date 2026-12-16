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

/// The acts and hands the tests go through.
enum PlainsActs {
    typealias Spot = PlainsLawn.Spot

    static let whole = stride(from: 0.0, through: 1, by: 0.05)
    static let child = Spot(x: 0.5, y: 0.3)
    static let middle = PlainsLawn.roundAbout(from: child, hand: nil)
    static let hands: [Spot?] = [nil, Spot(x: 0.66, y: 0.3), Spot(x: 0.34, y: 0.35), Spot(x: 0.52, y: 0.2)]

    static let acts: [PlainsStage.Act] = whole.flatMap { part -> [PlainsStage.Act] in
        [
            .grass(part), .onceRound(part, around: middle), .drum(part), .stick(part), .ant(part), .goingOff(part),
            .holdingOutHand(taken: part), .lift(part)
        ]
    } + PlainsStage.Sit.allCases.map { .sitting($0) }
        + [
            .walking(isTogether: true, moves: true), .walking(isTogether: true, moves: false),
            .walking(isTogether: false, moves: false), .lookingBack, .shadow, .bench
        ]

    static func play(
        _ cast: PlainsCast, _ act: PlainsStage.Act, way: PlainsStage.Way? = .twoFeet, hand: Spot? = nil, heading: Double = 1
    ) -> PlainsPlay {
        PlainsPlay(cast: cast, moment: PlainsMoment(
            act: act, way: way, start: Spot(x: 0.47, y: 0), child: child, hand: hand, heading: heading, dew: PlainsDew(),
            hedgehog: nil
        ), time: nil)
    }
}

func parts(of node: ArtNode) -> [String] { node.all.map(\.part) }

func distance(_ one: ArtVector, _ other: ArtVector) -> Double {
    ((one.x - other.x) * (one.x - other.x) + (one.y - other.y) * (one.y - other.y)).squareRoot()
}

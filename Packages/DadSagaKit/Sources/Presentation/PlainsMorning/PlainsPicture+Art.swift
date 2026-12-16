import Domain
import HeroArt

// MARK: - The picture, as HeroArt draws it

extension PlainsStage {
    init(cast: PlainsCast, picture: PlainsPicture) {
        self.init(
            cast: cast, act: picture.act.art, way: picture.way.map(Way.init), start: picture.start.art,
            child: picture.child.art, hand: picture.hand?.art, heading: picture.heading, dew: picture.dew.art,
            hedgehog: picture.hedgehog
        )
    }
}

extension PlainsCast {
    init(_ players: GamePlayers) {
        self.init(
            dad: GameDad(players.dad),
            // Only a born child has this game.
            childStage: players.child.stage.avatarStage ?? .baby,
            childGender: players.child.gender.avatarGender,
            childSkin: players.child.skin.avatarSkin,
            childFeatures: players.child.look.avatarFeatures
        )
    }
}

extension PlainsPlaces {
    static let drawn = PlainsPlaces(
        spot: { LawnSpot(PlainsLawn.spot(at: $0)) },
        point: { PlainsLawn.point(of: $0.art) },
        beside: { PlainsLawn.beside($0.art, at: $1).map(LawnSpot.init) },
        roundAbout: { LawnSpot(PlainsLawn.roundAbout(from: $0.art, hand: $1?.art)) },
        onceRound: { LawnSpot(PlainsLawn.onceRound($0.art, from: $1.art, progress: $2)) }
    )
}

private extension LawnSpot {
    init(_ spot: PlainsLawn.Spot) { self.init(x: spot.x, y: spot.y) }

    var art: PlainsLawn.Spot { PlainsLawn.Spot(x: x, y: y) }
}

private extension PlainsStage.Way {
    init(_ way: PlainsWay) {
        self = switch way {
        case .allFours: .allFours
        case .twoFeet: .twoFeet
        case .blanket: .blanket
        }
    }
}

private extension PlainsPicture.Dew {
    var art: PlainsDew {
        PlainsDew(child: child.map(\.art), hand: hand.map(\.art), brushed: brushed.map { $0.map(\.art) })
    }
}

private extension PlainsPicture.Act {
    var art: PlainsStage.Act {
        switch self {
        case .grass(let part): .grass(part)
        case let .walking(isTogether, moves): .walking(isTogether: isTogether, moves: moves)
        case .sitting(.looking): .sitting(.looking)
        case .sitting(.patting): .sitting(.patting)
        case .sitting(.toes): .sitting(.toes)
        case let .onceRound(part, middle): .onceRound(part, around: middle.art)
        case .drum(let part): .drum(part)
        case .lookingBack: .lookingBack
        case .playing(.stick, let part): .stick(part)
        case .playing(.ant, let part): .ant(part)
        case .playing(.shadow, _): .shadow
        case .goingOff(let part): .goingOff(part)
        case .holdingOutHand(let taken): .holdingOutHand(taken: taken)
        case .lift(let part): .lift(part)
        case .bench: .bench
        }
    }
}

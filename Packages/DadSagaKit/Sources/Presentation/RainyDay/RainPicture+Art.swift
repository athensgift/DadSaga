import Domain
import HeroArt

// MARK: - The picture, as HeroArt draws it

extension NoLandStage {
    init(cast: NoLandCast, picture: RainPicture) {
        let scene: Scene = switch picture {
        case .porch(let porch): .porch(NoLandDressing(
            pieces: porch.things.map(\.art), child: porch.child.art, coat: porch.coat.art, boots: porch.boots.map(\.art),
            hasBucket: porch.hasBucket, goat: porch.goat.art
        ))
        case .yard(let yard): .yard(NoLandStamping(
            puddles: yard.puddles.map { puddle in
                NoLandStamping.Puddle(spot: puddle.place.yardArt, size: puddle.size.rawValue - 1, fill: puddle.fill)
            },
            child: yard.child.yardArt, pair: yard.pair.art, prints: yard.prints.map(\.yardArt), goat: yard.goat.art,
            coat: yard.coat.art, boots: yard.boots.map(\.art)
        ))
        }
        self.init(cast: cast, scene: scene)
    }
}

extension NoLandCast {
    init(_ players: GamePlayers) {
        self.init(
            dad: GameDad(players.dad),
            // Only a born child has this game.
            childStage: players.child.stage.avatarStage ?? .toddler,
            childGender: players.child.gender.avatarGender,
            childSkin: players.child.skin.avatarSkin,
            childFeatures: players.child.look.avatarFeatures
        )
    }
}

extension RainPlaces {
    static let drawn = RainPlaces(
        hand: { NoLandPorch.hand($0.art) },
        arm: NoLandPorch.arm,
        home: { NoLandPorch.home($0.art, order: $1) },
        child: NoLandPorch.child,
        feet: NoLandPorch.feet,
        reach: NoLandPorch.reach,
        noticed: NoLandPorch.noticed,
        spot: {
            let spot = NoLandYard.spot(at: $0)
            return LawnSpot(x: spot.x, y: spot.y)
        }
    )
}

// MARK: The porch

private extension RainBoots {
    var art: NoLandBoots {
        switch self {
        case .stripes: .stripes
        case .spots: .spots
        case .frogs: .frogs
        }
    }
}

private extension RainCoat {
    var art: NoLandCoat {
        switch self {
        case .plain: .plain
        case .spots: .spots
        case .stripes: .stripes
        }
    }
}

private extension RainPiece {
    var art: NoLandPiece {
        switch self {
        case .boots(let boots): .boots(boots.art)
        case .woollyHat: .woollyHat
        case .rainHat: .rainHat
        case .bucket: .bucket
        }
    }
}

private extension RainHand {
    var art: NoLandDressing.Hand {
        switch self {
        case .left: .left
        case .right: .right
        }
    }
}

private extension GoatMood {
    var art: NoLandDressing.Goat {
        switch self {
        case .stares: .stares
        case .sniffs: .sniffs
        case .licksRain: .licksRain
        }
    }
}

private extension RainRefusal {
    var art: NoLandDressing.Refusal {
        switch self {
        case .palm: .palm
        case .head: .head
        case .noodle: .noodle
        case .elsewhere: .elsewhere
        case .coatStand: .coatStand
        }
    }
}

private extension BootsAnswer {
    var art: NoLandDressing.Answer {
        switch self {
        case .reach: .reach
        case .onHand: .onHand
        case .swap: .swap
        case .oneOfEach: .oneOfEach
        }
    }
}

private extension RainPorch.Placed {
    var art: NoLandDressing.Placed {
        let piece: NoLandPiece = switch thing {
        case .piece(let piece): piece.art
        case let .boot(boots, isFirst): .boot(boots.art, isFirst: isFirst)
        }
        return switch place {
        case .home(let order): NoLandDressing.Placed(piece, .home(order: order))
        case .hand(let hand): NoLandDressing.Placed(piece, .hand(hand.art))
        case .finger(let point): NoLandDressing.Placed(piece, .finger(point))
        case .arm: NoLandDressing.Placed(piece, .arm)
        case .goat: NoLandDressing.Placed(piece, .goat)
        }
    }
}

private extension RainPorch.Child {
    var art: NoLandDressing.Child {
        switch self {
        case .waiting: .waiting
        case let .refusing(refusal, much, from): .refusing(refusal.art, much, from: from)
        case .looking: .looking
        case let .choosing(answer, hand, part): .choosing(answer.art, hand: hand.art, part)
        case .holdingOutFoot: .holdingOutFoot
        case let .refusingHats(refusals, part): .refusingHats(refusals.map(\.art), part)
        case .wantingBucket: .wantingBucket
        case .keepingFeet: .keepingFeet
        case .leaving(let part): .leaving(part)
        case .wrapped: .wrapped
        }
    }
}

// MARK: The yard

private extension LawnSpot {
    var yardArt: NoLandYard.Spot { NoLandYard.Spot(x: x, y: y) }
}

private extension RainStamping.Pair {
    var art: NoLandStamping.Pair {
        switch self {
        case .standing: .standing
        case .walking(let steps): .walking(steps)
        case .bending(let part): .bending(part)
        case .hopping(let part): .hopping(part)
        case let .splashing(part, strength): .splashing(part, strength: strength)
        }
    }
}

private extension RainStamping.Goat {
    var art: NoLandStamping.Goat {
        switch self {
        case .watching: .watching
        case .wet(let part): .wet(part)
        case .eyeingPuddle: .eyeingPuddle
        case .goingIn(let part): .goingIn(part)
        }
    }
}

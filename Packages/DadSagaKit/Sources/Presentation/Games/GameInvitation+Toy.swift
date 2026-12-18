import HeroArt
import WorldToys

extension WorldToy {
    /// The toy with the family as it looks on home. How old each draws the child is its own (ADR-0146 §1).
    init(_ game: GameInvitation.Game) {
        self = switch game {
        case .harbour(let dad): .harbour(GameDad(dad))
        case .swamp(let players): .swamp(SwampCast(players))
        case .plains(let players): .plains(PlainsCast(players))
        case .noLand(let players): .noLand(NoLandCast(players))
        case .whyKingdom(let players): .whyKingdom(WhyCast(players))
        }
    }
}

private extension SwampCast {
    init(_ players: GamePlayers) {
        self.init(
            dad: GameDad(players.dad),
            childGender: players.child.gender.avatarGender,
            childSkin: players.child.skin.avatarSkin,
            childFeatures: players.child.look.avatarFeatures
        )
    }
}

private extension PlainsCast {
    init(_ players: GamePlayers) {
        self.init(
            childGender: players.child.gender.avatarGender,
            childSkin: players.child.skin.avatarSkin,
            childFeatures: players.child.look.avatarFeatures
        )
    }
}

private extension NoLandCast {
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

private extension WhyCast {
    init(_ players: GamePlayers) {
        self.init(
            childGender: players.child.gender.avatarGender,
            childSkin: players.child.skin.avatarSkin,
            childFeatures: players.child.look.avatarFeatures
        )
    }
}

import Domain
import HeroArt

// MARK: - The picture, as HeroArt draws it

extension HarbourPicture {
    var art: HarbourStage.Picture {
        switch self {
        case let .crate(pulled, lid): .crate(pulled: pulled, lid: lid)
        case .waiting: .waiting
        case let .seat(passenger, closed, carried): .seat(passenger.art, closed: closed, carried: carried?.art)
        case let .cot(gifts, press, peek): .cot(gifts.map(\.art), press: press, peek: peek)
        case .lamp(let light): .lamp(beam: light.beam, answered: Set(light.answered.map { HarbourBoat($0) }))
        case .singing(let gullJoins): .singing(gullJoins: gullJoins)
        case .sea: .sea
        }
    }
}

extension HarbourPlaces {
    static let drawn = HarbourPlaces(
        gifts: { gifts in
            let places = HarbourStage.Gift.places(in: gifts.map(HarbourStage.Gift.init))
            return Dictionary(uniqueKeysWithValues: gifts.map { ($0, places[HarbourStage.Gift($0)] ?? .zero) })
        },
        atTheSeat: HarbourStage.atTheSeat,
        overTheSeat: HarbourStage.overTheSeat,
        armLengths: HarbourStage.armLengths,
        width: GameStage.width
    )
}

private extension HarbourPicture.Passenger {
    var art: HarbourStage.Passenger {
        switch self {
        case .nobody: .nobody
        case .gull: .gull
        case .teddy(let lean): .teddy(lean: lean)
        }
    }
}

private extension HarbourPicture.Hold {
    var art: HarbourStage.Hold {
        switch self {
        case .finger(let place): .finger(place)
        case .seat: .seat
        }
    }
}

private extension HarbourPicture.Gift {
    var art: HarbourStage.PlacedGift {
        let spot: HarbourStage.GiftSpot = switch spot {
        case .cot: .cot
        case .finger(let place): .finger(place)
        case .loft: .loft
        }
        return HarbourStage.PlacedGift(HarbourStage.Gift(gift), spot)
    }
}

private extension HarbourPicture.Light {
    /// 0 to 1, from left to right.
    var beam: Double {
        let start = answered.last.map { HarbourBoat($0).beam } ?? 0
        guard let next else { return start }
        return start + (HarbourBoat(next).beam - start) * share
    }
}

private extension HarbourStage.Gift {
    init(_ gift: HarbourGift) {
        self = switch gift {
        case .pillow: .pillow
        case .duvet: .duvet
        case .bumper: .bumper
        case .nest: .nest
        case .wedge: .wedge
        case .rabbit: .rabbit
        case .whale: .whale
        }
    }
}

private extension HarbourBoat {
    init(_ helper: HarbourHelper) {
        self = switch helper {
        case .food: .food
        case .roughHours: .roughHours
        case .knowsBabies: .knowsBabies
        }
    }
}

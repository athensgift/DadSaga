import CoreGraphics
import Domain

/// What the picture shows now, whoever draws it (ADR-0037 §1). `HarbourPicture+Art` says it to HeroArt. Places are in the
/// stage's units.
enum HarbourPicture: Equatable {
    enum Passenger: Equatable {
        case nobody, gull
        /// Degrees to one side.
        case teddy(lean: Double)
    }

    /// What holds the teddy over the seat.
    enum Hold: Equatable {
        case finger(CGPoint)
        /// Let go: it sits down.
        case seat
    }

    enum Spot: Equatable {
        case cot
        case finger(CGPoint)
        case loft
    }

    struct Gift: Equatable {
        let gift: HarbourGift
        let spot: Spot
    }

    /// The light on its way from the boat that answered last, or from the pier, to the next one.
    struct Light: Equatable {
        let answered: [HarbourHelper]
        /// `nil` once all have answered: it stays on the last.
        let next: HarbourHelper?
        let share: Double
    }

    case crate(pulled: Double, lid: Double)
    case waiting
    case seat(Passenger, closed: Double, carried: Hold?)
    case cot([Gift], press: Double?, peek: Double)
    case lamp(Light)
    case singing(gullJoins: Bool)
    case sea
}

/// Where things are in the drawing, for his finger to find them, in the stage's units.
struct HarbourPlaces {
    /// Where each of an evening's gifts lies in the cot.
    let gifts: @Sendable ([HarbourGift]) -> [HarbourGift: CGPoint]
    /// A hand that holds the teddy as it sits in the car seat.
    let atTheSeat: CGPoint
    /// A hand that holds the teddy over the seat.
    let overTheSeat: CGPoint
    /// The pulls that bring the boat in.
    let armLengths: Int
    let width: Double
}

import CoreGraphics
import Domain

/// What the picture shows now, whoever draws it (ADR-0037 §1). `RainPicture+Art` says it to HeroArt. Every part goes from 0
/// to 1.
enum RainPicture: Equatable {
    case porch(RainPorch)
    case yard(RainStamping)
}

/// The porch as they dress, and at the end.
struct RainPorch: Equatable {
    enum Thing: Equatable {
        case piece(RainPiece)
        /// One of the chosen, for the foot the child holds out.
        case boot(RainBoots, isFirst: Bool)
    }

    enum Place: Equatable {
        /// `order`: the first or the second pair on the rack.
        case home(order: Int)
        case hand(RainHand)
        case finger(CGPoint)
        case arm
        case goat
    }

    struct Placed: Equatable {
        let thing: Thing
        let place: Place
    }

    enum Child: Equatable {
        case waiting
        case refusing(RainRefusal, Double, from: CGPoint?)
        case looking
        case choosing(BootsAnswer, hand: RainHand, Double)
        case holdingOutFoot
        case refusingHats([RainRefusal], Double)
        case wantingBucket
        case keepingFeet
        case leaving(Double)
        case wrapped
    }

    var things: [Placed]
    var child: Child
    var boots: [RainBoots]
    var hasBucket: Bool
    var coat: RainCoat
    var goat: GoatMood
}

/// The yard and its puddles.
struct RainStamping: Equatable {
    enum Pair: Equatable {
        case standing
        /// So many steps so far.
        case walking(Double)
        case bending(Double)
        case hopping(Double)
        case splashing(Double, strength: Int)
    }

    enum Goat: Equatable {
        case watching
        case wet(Double)
        case eyeingPuddle
        case goingIn(Double)
    }

    struct Water: Equatable {
        let place: LawnSpot
        let size: Puddle.Size
        let fill: Double
    }

    var puddles: [Water]
    var child: LawnSpot
    var pair: Pair
    var prints: [LawnSpot]
    var goat: Goat
    var boots: [RainBoots]
    var coat: RainCoat
}

/// Water that reached the screen, for the drops on the glass.
struct RainThrow: Equatable {
    let id: Int
    /// From 1 to 3, and 4 for the goat's.
    let strength: Int
}

/// Where things are in the drawing, for his finger to find them. Points are in the stage's units.
struct RainPlaces: Sendable {
    let hand: @Sendable (RainHand) -> CGPoint
    let arm: CGPoint
    let home: @Sendable (RainPiece, Int) -> CGPoint
    let child: CGPoint
    let feet: CGPoint
    /// How near the child a piece gets its whole "no", and from where the "no" begins to grow.
    let reach: Double
    let noticed: Double
    /// The place in the yard under a point.
    let spot: @Sendable (CGPoint) -> LawnSpot
}

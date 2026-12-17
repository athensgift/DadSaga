import CoreGraphics
import Domain

/// What the picture shows now, whoever draws it (ADR-0037 §1). `PlainsPicture+Art` says it to HeroArt.
struct PlainsPicture: Equatable {
    /// How the child sits when he pulled ahead. It looks at him in all three.
    enum Sit: CaseIterable { case looking, patting, toes }

    /// Every number goes from 0 to 1.
    enum Act: Equatable {
        case grass(Double)
        case walking(isTogether: Bool, moves: Bool)
        case sitting(Sit)
        case onceRound(Double, around: LawnSpot)
        case drum(Double)
        case lookingBack
        case playing(PlainsFind, Double)
        case goingOff(Double)
        case holdingOutHand(taken: Double)
        case lift(Double)
        case bench
    }

    /// Where the dew is gone.
    struct Dew: Equatable {
        var child: [LawnSpot] = []
        var hand: [LawnSpot] = []
        /// A line for each touch.
        var brushed: [[LawnSpot]] = []
    }

    var act: Act
    var way: PlainsWay?
    var start: LawnSpot
    var child: LawnSpot
    /// `nil` for no hand.
    var hand: LawnSpot?
    /// Which way the child goes, from -1 (left) to 1 (right).
    var heading: Double
    var dew = Dew()
    /// How far across it is; `nil` while it isn't there.
    var hedgehog: Double?
}

/// Where things are in the drawing, for his finger to find them. Points are in the stage's units.
struct PlainsPlaces: Sendable {
    /// The place on the lawn under a point.
    let spot: @Sendable (CGPoint) -> LawnSpot
    let point: @Sendable (LawnSpot) -> CGPoint
    /// The place a point means that is as high as the child at a place is, on it or next to it; `nil` elsewhere.
    let beside: @Sendable (LawnSpot, CGPoint) -> LawnSpot?
    /// What the child goes round, from where it is and where his hand is.
    let roundAbout: @Sendable (LawnSpot, LawnSpot?) -> LawnSpot
    /// Where it is so far round it: the place, where it began, from 0 to 1.
    let onceRound: @Sendable (LawnSpot, LawnSpot, Double) -> LawnSpot
}

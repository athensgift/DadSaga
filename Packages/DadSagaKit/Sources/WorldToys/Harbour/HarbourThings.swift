import Foundation

// What there is in the harbour. No ship, no baby and no word of either: the pregnancy may have ended (ADR-0137).

struct HarbourLantern {
    let foot: CGPoint, size: Double
    var ember = Ember()
    var swing = 0.0, speed = 0.0
}

struct HarbourHouse {
    let x: Double, width: Double, height: Double
    let isSteep: Bool, hasChimney: Bool
}

struct HarbourWindow {
    let place: CGPoint, size: Double
    var ember = Ember()
}

struct HarbourStar {
    let place: CGPoint, size: Double
    /// 0 to 1: the order they come out in, and where each is in its twinkling.
    let rank: Double, phase: Double
    var ember = Ember()
}

struct HarbourBoat {
    enum Kind: CaseIterable { case rowing, sail, fishing, awning, skiff }

    let kind: Kind
    var place: CGPoint, home: CGPoint
    var speed = CGVector.zero, ember = Ember()
    var heave = HarbourSpring(), roll = HarbourSpring(), facing = HarbourSpring()

    init(kind: Kind, home: CGPoint, facing way: Double) {
        self.kind = kind
        place = home
        self.home = home
        facing = HarbourSpring(value: way, goal: way)
    }
}

struct HarbourDrop {
    var place: CGPoint, speed: CGVector
    let size: Double
    /// Where it is water again.
    let floor: Double
    var age = 0.0
}

struct HarbourFish {
    var place: CGPoint, speed = CGVector.zero, phase: Double
    var leap: HarbourLeap?
}

struct HarbourLeap {
    let start: CGPoint, end: CGPoint
    let height: Double, seconds: Double
    /// Below 0 until its turn comes.
    var time = 0.0
}

/// Where the teddy is: out of sight, in its boat, in his arms, or in the air between the two.
enum HarbourTeddyPlace: Equatable { case away, sailing(isIn: Bool), moored, leaping(Double), held, hopping(Double) }

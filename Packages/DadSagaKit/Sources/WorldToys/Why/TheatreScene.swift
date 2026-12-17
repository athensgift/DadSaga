import CoreGraphics

/// One toy and its shadow.
struct Piece {
    let prop: Prop
    /// Its foot on the floor, and how far over it.
    var place: CGPoint
    var lift = 0.0
    var turn = 0.0
    /// Longer (over 0) or flatter (under it) for a moment.
    var give = 0.0
    var figure = Figure()
    /// How much light falls on it.
    var light = 0.0
    var shadow = CGPoint.zero
    var size = 1.0
    var tilt = 0.0
    var isHeld = false
    /// Who carries it in the end, or itself.
    var group = 0

    init(prop: Prop, place: CGPoint) {
        self.prop = prop
        self.place = place
    }
}

struct Bird {
    var place: CGPoint
    var speed = CGVector.zero
    var size = 0.5
    var flap = 0.0, bend = 0.0, perched = 0.0, turn = 0.0

    init(place: CGPoint) { self.place = place }
}

/// A small thing that leaves a shadow: in the air for a moment, and gone.
struct Mark {
    enum Kind { case leaf, drop, note }
    let kind: Kind
    var place: CGPoint
    var speed: CGVector
    let size: Double
    var age = 0.0
    let seconds: Double
    var part: Double { age / seconds }
}

/// A ring that opens where there is something to touch.
struct TouchHint {
    let place: CGPoint
    /// How far it has come, 0 to 1.
    let part: Double
    let size: Double
    /// With Reduce Motion it doesn't grow: it only comes and goes.
    let isStill: Bool
}

/// What moves a toy, and is not drawn.
struct PieceBody {
    var place: PointSpring
    var goal: CGPoint
    var fall = 0.0
    var isAir = false
    var hold = Spring(0), turn = Spring(0), give = Spring(0), hang = Spring(0), load = Spring(0), free = Spring(1)
    var seated = Spring(0), bloom = Spring(0)
    var last: CGPoint
    /// The trick it does: how far in, and whether another was asked for meanwhile.
    var trick: Double?
    var again = false
    /// Whom it rides, and how far it has come from where its shadow was.
    var host: Int?
    var from: Cast
    var change = 1.0
    var called = 0
    /// Its living shadow's own room on the wall, and how large it is there.
    var spot = Spring(0), fit = Spring(1)
    /// Where it was to be before he took it.
    var origin: CGPoint
    /// When he last touched it.
    var touched = 0
    /// On its way back to the rug: where its shadow stays as it fades.
    var left: Cast?
    var lastSize = 1.0

    init(home: CGPoint) {
        place = PointSpring(home)
        goal = home
        origin = home
        last = home
        from = Cast(place: .zero, size: 1, tilt: 0)
    }

    /// A shadow's foot on the wall, or on who carries it, how large it is, and its turn.
    struct Cast {
        var place: CGPoint
        var size: Double
        var tilt: Double

        init(place: CGPoint, size: Double, tilt: Double) {
            self.place = place
            self.size = size
            self.tilt = tilt
        }

        init(_ piece: Piece) { self.init(place: piece.shadow, size: piece.size, tilt: piece.tilt) }
    }
}

import Foundation

// What the harbour remembers from one frame to the next, by what it is about.

/// His finger, and the light that stays with it.
struct HarbourFinger {
    var light = CGPoint.zero
    /// 0 to 1: how much it shines.
    var power = 0.0
    var isDown = false
    /// For how long it has been down, and for how long it hasn't touched anything.
    var held = 0.0
    var idle = 1.5
    /// Where the last frame saw it, how fast it goes, and its way since he last felt the water.
    var last = CGPoint.zero
    var velocity = CGVector.zero
    var sinceTap = 0.0

    var pace: Double { hypot(velocity.dx, velocity.dy) }
    var isSlow: Bool { pace < 420 }
}

/// How far the evening has gone.
struct HarbourEvening {
    /// How deep it is, 0 to 1, how much the lighthouse shines, and where its beam points, in radians.
    var night = 0.0
    var lamp = 0.0
    var turn = 2.6
    var tower = Ember()
    /// How much of the harbour is lit, and whether nearly all of it is, and for how long.
    var share = 0.0
    var isFestive = false
    var festive = 0.0
}

/// The small light of its own that shows him the water, while he does nothing.
struct HarbourHint {
    var place = CGPoint.zero
    var power = 0.0
    var turn = 0.0
    var count = 0
    var start = CGPoint.zero, end = CGPoint.zero
}

/// The teddy, its boat, and the way between it and him.
struct HarbourVoyage {
    var teddy = HarbourTeddyPlace.away
    var boat = HarbourBoat(kind: .rowing, home: .zero, facing: -1)
    var hop = HarbourSpring()
    /// How far in the boat is: 0 out of sight, 1 at the pier.
    var value = 0.0
    var speed = 0.0
    var sinceTeddy = 0.0
    /// Touched in the air: it goes back as soon as it has landed.
    var isAskedBack = false
    /// It comes or goes by itself, not by his hand, so the phone doesn't answer it (ADR-0146 §7).
    var isOwnDoing = false
    /// The teddy has come once since the lights were last down.
    var hasCome = false
}

/// What moves the dad.
struct HarbourMood {
    var look = HarbourSpring()
    var smile = HarbourSpring()
    var wave = HarbourSpring()
    var hold = HarbourSpring()
    var hug = HarbourSpring()
    var dangle = HarbourSpring()
    /// Seconds since he began to.
    var waving = 9.0
    var hugging = 9.0
}

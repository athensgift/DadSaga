import Foundation

/// One shadow's moment. `life` 0 is the toy's own shadow and 1 the creature; everything between is drawn too.
struct Figure {
    var life = 0.0
    /// The room's time, for all that sways. It stands still with Reduce Motion, and the faces' own goes on.
    var time = 0.0
    var faceTime = 0.0
    /// The room's one beat, in radians.
    var beat = 0.0
    /// Seconds since it came alive.
    var age = 0.0
    /// The same, for what it does by itself now and then: 0 with Reduce Motion.
    var ownTime = 0.0
    /// 0 to 1 while it does its trick.
    var trick = 0.0
    /// How hard it dances: more with music.
    var music = 0.0
    /// 1 while it stands by itself, 0 aboard another.
    var free = 1.0
    /// How much of it is taken by somebody aboard.
    var load = 0.0
    /// 1 as it hangs from a finger.
    var hang = 0.0
    /// Others near it: the tree bears apples.
    var bloom = 0.0
    var legs = 0.0
    /// 1 as it sits on a branch.
    var seated = 0.0

    /// Once up and down with the trick.
    var leap: Double { sin(trick * .pi) }
    var blink: Double { (faceTime + 1.3).truncatingRemainder(dividingBy: 3.7) < 0.15 ? 0.15 : 1 }
}

/// Every figure stands with the middle of its foot at zero, as its toy does.
extension Ink {
    mutating func draw(_ prop: Prop, _ figure: Figure) {
        switch prop {
        case .teddy: bear(figure)
        case .bucket: boat(figure)
        case .stick: tree(figure)
        case .box: elephant(figure)
        case .ball: balloon(figure)
        }
    }
}

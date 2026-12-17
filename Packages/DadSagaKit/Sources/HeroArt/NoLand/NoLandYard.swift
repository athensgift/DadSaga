import CoreGraphics

/// The yard the two of them stamp through, seen from the porch: the fence at the back, and the goat behind it.
public enum NoLandYard {
    /// A place in it from above, in widths of the yard: `x` from 0, left, to 1, right, and `y` from 0, the front.
    public struct Spot: Hashable, Sendable {
        public let x, y: Double

        public init(x: Double, y: Double) {
            self.x = x
            self.y = y
        }
    }

    /// Where the fence stands.
    static let back = 0.62
    static let fence = 158.0
    /// The goat's puddle, and where it waits beside it.
    static let goatsPuddle = CGPoint(x: 340, y: 140)
    static let goat = CGPoint(x: 282, y: 142)

    /// On the canvas. Further back, things are nearer each other and smaller.
    public static func point(of spot: Spot) -> CGPoint {
        CGPoint(x: 195 + (spot.x - 0.5) * 350 * depth(spot.y), y: 284 - spot.y / back * 102)
    }

    public static func spot(at point: CGPoint) -> Spot {
        let y = min(back - 0.04, max(0, (284 - point.y) / 102 * back))
        return Spot(x: min(0.97, max(0.03, 0.5 + (point.x - 195) / 350 / depth(y))), y: y)
    }

    static func depth(_ y: Double) -> Double { 1 - 0.24 * min(1, max(0, y / back)) }
}

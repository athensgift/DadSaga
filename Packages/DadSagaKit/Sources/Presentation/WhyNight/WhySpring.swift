import CoreGraphics

/// A value that gets to its target as a thing with weight does.
struct WhySpring: Equatable {
    var value: Double
    var speed = 0.0

    init(_ value: Double) { self.value = value }

    /// `pace` in turns a second. With a `damping` of 1 it comes to rest without passing its target; less swings about it.
    mutating func step(to target: Double, pace: Double, damping: Double, seconds: Double) {
        let turn = 2 * Double.pi * pace
        // In small parts: one long part, after a late frame, would throw it off the screen.
        let parts = max(2, (seconds * 240).rounded(.up))
        let part = seconds / parts
        for _ in 0..<Int(parts) {
            speed += ((target - value) * turn * turn - 2 * damping * turn * speed) * part
            value += speed * part
        }
        // At rest it is still, so that a picture where nothing moves is the same picture.
        if abs(target - value) < 0.002, abs(speed) < 0.01 { rest(at: target) }
    }

    mutating func rest(at target: Double) { self = WhySpring(target) }
}

struct WhyPlaceSpring: Equatable {
    var x, y: WhySpring

    init(_ place: CGPoint) {
        x = WhySpring(place.x)
        y = WhySpring(place.y)
    }

    var place: CGPoint { CGPoint(x: x.value, y: y.value) }

    mutating func step(to target: CGPoint, pace: Double, damping: Double, seconds: Double) {
        x.step(to: target.x, pace: pace, damping: damping, seconds: seconds)
        y.step(to: target.y, pace: pace, damping: damping, seconds: seconds)
    }
}

extension CGPoint {
    func moved(_ across: Double, _ down: Double) -> CGPoint { CGPoint(x: x + across, y: y + down) }

    func distance(to other: CGPoint) -> Double {
        ((x - other.x) * (x - other.x) + (y - other.y) * (y - other.y)).squareRoot()
    }
}

extension Double {
    func clamped(_ low: Double, _ high: Double) -> Double { min(max(self, low), high) }

    /// 0 to 1, slow at both ends.
    var eased: Double {
        let part = clamped(0, 1)
        return part * part * (3 - 2 * part)
    }

    /// This far of the way to `end`, from 0 to 1.
    func towards(_ end: Double, by part: Double) -> Double { self + (end - self) * part }
}

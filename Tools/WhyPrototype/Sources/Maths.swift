import CoreGraphics
import Foundation

extension CGPoint {
    static func + (a: CGPoint, b: CGPoint) -> CGPoint { CGPoint(x: a.x + b.x, y: a.y + b.y) }
    static func - (a: CGPoint, b: CGPoint) -> CGPoint { CGPoint(x: a.x - b.x, y: a.y - b.y) }
    static func * (a: CGPoint, k: Double) -> CGPoint { CGPoint(x: a.x * k, y: a.y * k) }
    static func += (a: inout CGPoint, b: CGPoint) { a = a + b }
    var length: Double { (x * x + y * y).squareRoot() }
    var unit: CGPoint { length < 0.001 ? .zero : self * (1 / length) }
    func dot(_ other: CGPoint) -> Double { x * other.x + y * other.y }
    func distance(to other: CGPoint) -> Double { (self - other).length }
    func mixed(_ other: CGPoint, _ t: Double) -> CGPoint { self + (other - self) * t }
}

func mix(_ a: Double, _ b: Double, _ t: Double) -> Double { a + (b - a) * t }

extension Double {
    func clamped(_ low: Double, _ high: Double) -> Double { min(max(self, low), high) }
    /// 0 to 1, easing in and out.
    var eased: Double { let t = clamped(0, 1); return t * t * (3 - 2 * t) }
}

/// A value that gets to its target as a thing with weight does.
struct Spring {
    var value: Double
    var velocity = 0.0

    init(_ value: Double) { self.value = value }

    /// `frequency` in turns per second; `damping` 1 doesn't overshoot, less does.
    mutating func step(to target: Double, frequency: Double, damping: Double, _ dt: Double) {
        let w = 2 * Double.pi * frequency
        // In small parts: one long part after a late frame would throw it off the screen.
        let parts = max(2, (dt * 240).rounded(.up))
        let h = dt / parts
        for _ in 0..<Int(parts) {
            velocity += (-(value - target) * w * w - 2 * damping * w * velocity) * h
            value += velocity * h
        }
    }
}

struct PointSpring {
    var x: Spring, y: Spring
    init(_ point: CGPoint) { x = Spring(point.x); y = Spring(point.y) }
    var value: CGPoint { CGPoint(x: x.value, y: y.value) }
    mutating func step(to target: CGPoint, frequency: Double, damping: Double, _ dt: Double) {
        x.step(to: target.x, frequency: frequency, damping: damping, dt)
        y.step(to: target.y, frequency: frequency, damping: damping, dt)
    }
}

extension CGFloat {
    func clamped(_ low: Double, _ high: Double) -> Double { Double(self).clamped(low, high) }
}

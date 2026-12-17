import CoreGraphics
import Foundation

/// A value that comes to where it is wanted like something on a spring.
struct MeadowSpring {
    var value: Double
    var speed = 0.0

    init(_ value: Double) { self.value = value }

    /// `tight`: how quick, in radians a second. `firm`: 1 stops without passing, less than 1 swings.
    mutating func pull(to wish: Double, tight: Double, firm: Double, _ seconds: Double) {
        // In small enough steps to stay steady when a frame comes late.
        let steps = max(1, (seconds * tight / 0.35).rounded(.up)), part = seconds / steps
        for _ in 0..<Int(steps) {
            speed += ((wish - value) * tight * tight - speed * 2 * firm * tight) * part
            value += speed * part
        }
    }
}

/// The meadow's own chance: the same animals every morning, and in every test.
struct MeadowChance {
    private var dice = 0.37

    mutating func next() -> Double {
        dice = (dice * 997.13 + 0.618).truncatingRemainder(dividingBy: 1)
        return dice
    }
}

func meadowGap(_ one: CGPoint, _ other: CGPoint) -> Double { hypot(one.x - other.x, one.y - other.y) }

import Foundation

/// A number that goes after its goal like a weight on a spring.
struct HarbourSpring {
    var value = 0.0, goal = 0.0, speed = 0.0

    /// `pace`: how quick, in radians a second. `damping`: 1 without a bounce.
    mutating func tick(_ seconds: Double, pace: Double, damping: Double = 1) {
        speed += (pace * pace * (goal - value) - 2 * damping * pace * speed) * seconds
        value += speed * seconds
    }
}

/// A light that wakes when his light comes near, stays a good while, and goes down slowly by itself.
struct Ember {
    private(set) var level = 0.0
    private var left = 0.0

    var isAwake: Bool { left > 0 }

    /// True when it was asleep.
    mutating func wake(for seconds: Double) -> Bool {
        let wasAsleep = left <= 0
        left = max(left, seconds)
        return wasAsleep
    }

    mutating func tick(_ seconds: Double) {
        left = max(0, left - seconds)
        level += ((left > 0 ? 1 : 0) - level) * (1 - exp(-seconds * (left > 0 ? 3.2 : 0.22)))
        if left <= 0, level < 0.004 { level = 0 }
    }
}

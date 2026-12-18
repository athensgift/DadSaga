import Foundation

/// How a value of the night gets to its goal.
enum SwampEase {
    /// Quick at first, then soft, the same at any frame rate.
    static func toward(_ value: Double, _ goal: Double, _ rate: Double, _ step: Double) -> Double {
        goal + (value - goal) * exp(-rate * step)
    }

    /// The same with a top speed, and all the way there.
    static func approach(_ value: Double, _ goal: Double, top: Double, _ step: Double) -> Double {
        let left = goal - value
        guard abs(left) > 0.0015 else { return goal }
        let eased = within(top * step, left * min(1, step * 7))
        return value + (abs(eased) < 0.06 * step ? (left > 0 ? 1 : -1) * min(abs(left), 0.06 * step) : eased)
    }

    static func smooth(_ value: Double) -> Double {
        let part = min(1, max(0, value))
        return part * part * (3 - 2 * part)
    }

    /// No further than `limit` from zero, to either side.
    static func within(_ limit: Double, _ value: Double) -> Double { max(-limit, min(limit, value)) }
}

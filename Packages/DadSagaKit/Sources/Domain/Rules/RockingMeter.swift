import Foundation

/// What the dad's hands do for the baby, at one moment.
public enum Handling: Hashable, Sendable {
    /// No gesture: what he is doing stays where it is.
    case still
    /// The gesture of what he is doing: rocking, stroking, holding close, tipping the bottle.
    case gentle
    /// Too quick: what he does waits until it is calm again.
    case abrupt
}

/// One reading of the phone, or of a finger dragging slowly across the picture (ADR-0133 §5).
public struct RockingSample: Hashable, Sendable {
    /// Degrees from upright, to either side.
    public let tilt: Double
    /// How hard the phone itself is being moved, in g, gravity left out. A finger has none.
    public let jolt: Double

    public init(tilt: Double, jolt: Double = 0) {
        self.tilt = tilt
        self.jolt = jolt
    }
}

/// Tells gentle rocking from an abrupt move, from one sample after another. No clock in it: each sample comes with the
/// seconds since the last one. Nothing asks for a hard move, and one only pauses the swaying (ADR-0133 §5).
public struct RockingMeter: Sendable {
    /// Starting values, to be tuned on a phone.
    enum Limit {
        /// Degrees a second: slower than this is a hand at rest.
        static let gentleFrom = 4.0
        /// Degrees a second: faster than this is abrupt.
        static let abruptFrom = 90.0
        static let abruptJolt = 0.5
        /// A swing stops for a moment at each end; it is still the same rocking.
        static let swingPause = 0.8
        /// How long it must be calm after an abrupt move.
        static let calmAgain = 1.0
        /// The speed is averaged over about this long, so one noisy sample isn't a move.
        static let smoothing = 0.12
    }

    private var lastTilt: Double?
    /// To one side or the other, so the noise of a sensor at rest cancels out.
    private var swing = 0.0
    /// Whichever way: quick shaking back and forth doesn't cancel out.
    private var speed = 0.0
    private var sinceGentle = Double.infinity
    private var sinceAbrupt = Double.infinity

    public init() {}

    /// What the dad is doing, now that `seconds` have passed since the last sample.
    public mutating func read(_ sample: RockingSample, seconds: Double) -> Handling {
        defer { lastTilt = sample.tilt }
        guard let lastTilt, seconds > 0 else { return sinceAbrupt < Limit.calmAgain ? .abrupt : .still }
        let now = (sample.tilt - lastTilt) / seconds
        let share = 1 - exp(-seconds / Limit.smoothing)
        swing += (now - swing) * share
        speed += (abs(now) - speed) * share
        sinceGentle += seconds
        sinceAbrupt += seconds
        if speed > Limit.abruptFrom || sample.jolt > Limit.abruptJolt {
            sinceAbrupt = 0
            sinceGentle = .infinity
        } else if abs(swing) > Limit.gentleFrom {
            sinceGentle = 0
        }
        if sinceAbrupt < Limit.calmAgain { return .abrupt }
        return sinceGentle < Limit.swingPause ? .gentle : .still
    }

    /// The finger was lifted: the next one may come down anywhere, and that isn't a move. An abrupt move isn't
    /// forgotten.
    public mutating func lift() {
        lastTilt = nil
        swing = 0
        speed = 0
    }

    /// `seconds` pass with no finger and no sensor: an abrupt move is forgotten after the same calm second.
    public mutating func rest(seconds: Double) -> Handling {
        lift()
        sinceGentle += seconds
        sinceAbrupt += seconds
        return sinceAbrupt < Limit.calmAgain ? .abrupt : .still
    }

    /// Forgets everything, as when the screen turned or he starts rocking again.
    public mutating func reset() {
        self = RockingMeter()
    }
}

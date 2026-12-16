import CoreGraphics

/// How the teddy moves in his hand (ADR-0136 §2): it hangs by the top of its head, its body swings under it like a
/// pendulum, and its arms, legs and ears follow late, each in its own time. In the units of the drawing it is on, y down.
///
/// Only the picture knows it: no rule of the game reads a swing. It moves in fixed steps, so it feels the same on a screen of
/// 60 or 120 frames a second, and with + − × ÷ alone, as everything in HeroArt.
struct HarbourTeddyMotion: Equatable, Sendable {
    /// What holds it up.
    enum Support: Equatable, Sendable {
        /// It hangs from his finger, a little under it so that its face shows.
        case finger(CGPoint)
        /// Nothing: it drops, lands sitting at this height, and slides no further than the sides.
        case ground(y: Double, sides: ClosedRange<Double>)
        /// It is drawn to sit with the top of its head here, such as `HarbourStage.seat`.
        case seat(CGPoint)
    }

    /// How large it is in his hand, next to its size in its own drawing.
    static let size = 1.2
    /// From the top of its head to what it sits on.
    static let sittingHeight = HarbourTeddyArt.sittingHeight * size

    /// Where the top of its head is.
    var place: CGPoint { CGPoint(x: across.value, y: down.value) }
    private(set) var pose: HarbourTeddyPose

    private var across: Spring
    private var down: Spring
    private var swing = Spring()
    private var nod = Spring()
    private var leftArm = Spring()
    private var rightArm = Spring()
    private var leftLeg = Spring()
    private var rightLeg = Spring()
    private var ears = Spring()
    private var lift = Spring()
    private var stretch = Spring()
    private var sit = Spring()
    /// Seconds in his hand: it is taken gently, so it doesn't jump to the finger.
    private var held = 0.0
    /// Sitting on something: turns true as it lands.
    private(set) var isDown: Bool
    /// What is left of the last call, shorter than a step.
    private var rest = 0.0

    /// Sitting, with the top of its head at `place`.
    init(sittingAt place: CGPoint) {
        across = Spring(value: place.x)
        down = Spring(value: place.y)
        sit = Spring(value: 1)
        isDown = true
        pose = .sitting
    }

    /// `isResting`, under Reduce Motion: it is where it is held, or down on its seat, at once and with nothing swinging.
    mutating func advance(seconds: Double, _ support: Support, isResting: Bool = false) {
        guard !isResting else { return settle(support) }
        rest += min(max(0, seconds), Feel.longest)
        while rest >= Feel.step {
            rest -= Feel.step
            step(support)
        }
        show()
    }

    private mutating func settle(_ support: Support) {
        let isHanging: Bool
        let spot: CGPoint
        switch support {
        case .finger(let finger): (spot, isHanging) = (Self.hung(from: finger), true)
        case .seat(let seat): (spot, isHanging) = (seat, false)
        case let .ground(y, sides):
            (spot, isHanging) = (CGPoint(x: Self.kept(across.value, in: sides), y: y - Self.sittingHeight), false)
        }
        self = HarbourTeddyMotion(sittingAt: spot)
        guard isHanging else { return }
        sit = Spring()
        isDown = false
        show()
    }

    /// Hanging at rest from `finger`.
    init(hangingFrom finger: CGPoint) {
        self.init(sittingAt: finger)
        settle(.finger(finger))
    }

    // MARK: One step

    private mutating func step(_ support: Support) {
        let before = (across: across.speed, down: down.speed)
        switch support {
        case .finger(let finger): hang(from: finger)
        case let .ground(y, sides): drop(to: y - Self.sittingHeight, sides: sides)
        case .seat(let seat): sitDown(at: seat)
        }
        // What the swing feels: how hard the place it hangs by is pulled, not how fast it goes.
        let pull = (across.speed - before.across) / Feel.step
        let fall = (down.speed - before.down) / Feel.step
        follow(pull: Feel.limited(pull, Feel.hardest), fall: Feel.limited(fall, Feel.hardest))
    }

    private mutating func hang(from finger: CGPoint) {
        let finger = Self.hung(from: finger)
        isDown = false
        held += Feel.step
        let grip = Feel.firstGrip + (Feel.grip - Feel.firstGrip) * min(1, held / Feel.takenIn)
        across.step(to: finger.x, pace: grip, damping: Feel.gripDamping)
        down.step(to: finger.y, pace: grip, damping: Feel.gripDamping)
        sit.step(to: 0, pace: 16, damping: 0.9)
    }

    private mutating func drop(to ground: Double, sides: ClosedRange<Double>) {
        held = 0
        // Let go lower than it can sit: it is put down, and comes up to its seat on the spring below.
        if !isDown, down.value > ground { isDown = true }
        if !isDown {
            down.speed += Feel.gravity * Feel.step
            down.value += down.speed * Feel.step
            if down.value >= ground {
                // Stuffing doesn't bounce much: what is left of the fall goes into its squash.
                down.value = ground
                stretch.speed -= Feel.limited(down.speed, 1400) * Feel.squash
                let bounce = down.speed * Feel.bounce
                down.speed = bounce > Feel.lastBounce ? -bounce : 0
                isDown = down.speed == 0
            }
        } else {
            // Picked up off another height, or the ground moved.
            down.step(to: ground, pace: 14, damping: 1)
            across.speed -= across.speed * Feel.friction * Feel.step
        }
        let inside = Self.kept(across.value, in: sides)
        if across.value == inside {
            across.value += across.speed * Feel.step
        } else {
            // Let go past a side: it drifts back in as it falls.
            across.step(to: inside, pace: 12, damping: 1)
        }
        // It starts to sit only near the ground, so it falls with its legs in the air.
        sit.step(to: ground - down.value < 46 ? 1 : 0, pace: 18, damping: 0.8)
    }

    private mutating func sitDown(at seat: CGPoint) {
        held = 0
        across.step(to: seat.x, pace: 11, damping: 0.85)
        down.step(to: seat.y, pace: 11, damping: 0.72)
        // It stays down once it is there, though it still gives a little.
        let isThere = abs(across.value - seat.x) < 1 && abs(down.value - seat.y) < 1
        isDown = isDown || (isThere && abs(across.speed) < 20 && abs(down.speed) < 20)
        sit.step(to: 1, pace: 12, damping: 0.75)
    }

    private mutating func follow(pull: Double, fall: Double) {
        // Sitting, it has something under it and hardly swings.
        let free = 1 - 0.82 * min(1, max(0, sit.value))
        swing.step(to: 0, pace: Feel.swing + 5 * (1 - free), damping: Feel.swingDamping + 0.5 * (1 - free),
                   push: pull * Feel.sideways * free)
        swing.keep(within: Feel.widest)
        nod.step(to: swing.value * 0.5, pace: 17, damping: 0.3)
        let carried = swing.value
        // No two limbs keep the same time.
        leftArm.step(to: carried, pace: Feel.arms * 0.94, damping: Feel.limbDamping)
        rightArm.step(to: carried, pace: Feel.arms * 1.06, damping: Feel.limbDamping)
        leftLeg.step(to: carried, pace: Feel.legs * 1.05, damping: Feel.limbDamping)
        rightLeg.step(to: carried, pace: Feel.legs * 0.95, damping: Feel.limbDamping)
        ears.step(to: nod.value - carried, pace: 24, damping: 0.22)
        lift.step(to: 0, pace: 11, damping: 0.42, push: fall * Feel.lift)
        lift.keep(within: 1)
        stretch.step(to: 0, pace: 21, damping: 0.3, push: -fall * Feel.stretch * free)
        stretch.keep(within: 0.2)
    }

    private mutating func show() {
        pose = HarbourTeddyPose(
            head: nod.value, body: swing.value,
            arms: .init(left: leftArm.value, right: rightArm.value),
            legs: .init(left: leftLeg.value, right: rightLeg.value),
            ears: Feel.limited(ears.value, 28), lift: max(-0.12, lift.value), sit: min(1, max(0, sit.value)),
            stretch: stretch.value
        )
    }

    private static func hung(from finger: CGPoint) -> CGPoint { CGPoint(x: finger.x, y: finger.y + Feel.reach) }

    private static func kept(_ value: Double, in sides: ClosedRange<Double>) -> Double {
        min(sides.upperBound, max(sides.lowerBound, value))
    }
}

// MARK: - The feel of it

/// Its weight, in one place. `pace` is how many radians a second a spring would go round undamped: 8 is a swing of 0.8
/// seconds.
private enum Feel {
    static let step = 1.0 / 240
    /// After a longer pause it goes on from where it was.
    static let longest = 0.1

    /// A fingertip covers about this much under its middle.
    static let reach = 14.0

    /// How closely it follows the finger: a little late, so it has weight.
    static let grip = 30.0
    static let firstGrip = 13.0
    static let takenIn = 0.22
    static let gripDamping = 0.82

    static let swing = 7.6
    static let swingDamping = 0.15
    /// Degrees a second squared, for each unit a second squared the finger pulls it.
    static let sideways = 1.15
    static let widest = 68.0
    static let hardest = 9000.0

    static let arms = 14.5
    static let legs = 12.0
    static let limbDamping = 0.27

    static let lift = 0.028
    static let stretch = 0.011

    static let gravity = 2400.0
    static let bounce = 0.24
    static let lastBounce = 70.0
    static let squash = 0.0042
    static let friction = 7.0

    static func limited(_ value: Double, _ size: Double) -> Double { min(size, max(-size, value)) }
}

private struct Spring: Equatable {
    var value = 0.0
    var speed = 0.0

    /// - Parameters:
    ///   - damping: 1 comes to rest without passing it, less swings about it.
    ///   - push: added to what the spring itself does.
    mutating func step(to target: Double, pace: Double, damping: Double, push: Double = 0) {
        speed += (pace * pace * (target - value) - 2 * damping * pace * speed + push) * Feel.step
        value += speed * Feel.step
    }

    /// A soft stop: at the limit it loses its speed.
    mutating func keep(within size: Double) {
        guard abs(value) > size else { return }
        value = Feel.limited(value, size)
        if value * speed > 0 { speed = 0 }
    }
}

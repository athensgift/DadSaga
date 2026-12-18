import Foundation

/// The gull sleeps on one leg of its evening and flies the other. His light wakes it; it flies where it likes.
struct Gull {
    enum Perch: CaseIterable { case post, lantern, boat, dad }
    /// Where it is, and how big it is drawn there.
    struct Spot { let place: CGPoint, size: Double }
    private enum Doing { case asleep, waking(Double), awake(Double), flying(Double) }

    private(set) var perch = Perch.post
    private(set) var place = CGPoint.zero
    private(set) var size = 1.0
    /// 0 folded, 1 wide open; where the wings are in a beat; how far it bends towards where it goes.
    private(set) var spread = HarbourSpring()
    private(set) var beat = 0.0
    private(set) var tilt = HarbourSpring()
    /// 0 asleep, 1 awake. Its eye, its neck.
    private(set) var awake = HarbourSpring()
    private(set) var stretch = HarbourSpring()
    /// -1 facing left as it is drawn, 1 right.
    private(set) var facing = HarbourSpring(value: -1, goal: -1)
    var hasLanded = false
    /// Reduce Motion: awake, it stays where it is, and flies only if he touches it.
    var isCalm = false

    private var doing = Doing.asleep
    private var start = Spot(place: .zero, size: 1)
    private var aside = CGVector.zero
    private var round = 1.0

    var isFlying: Bool { if case .flying = doing { true } else { false } }

    mutating func settle(on perch: Perch, at spot: Spot) {
        self.perch = perch
        place = spot.place
        size = spot.size
        spread = HarbourSpring()
        doing = .asleep
    }

    /// The light is near it.
    mutating func notice() { if case .asleep = doing { doing = .waking(0) } }

    /// Touched: off at once.
    mutating func startle() {
        guard !isFlying else {
            // In the air it only turns a somersault of joy.
            tilt.speed += 14
            return
        }
        awake.goal = 1
        takeOff()
    }

    private mutating func takeOff() {
        start = Spot(place: place, size: size)
        aside = .zero
        round = -round
        let next = Perch.allCases.firstIndex(of: perch) ?? 0
        perch = Perch.allCases[(next + 1) % Perch.allCases.count]
        doing = .flying(0)
    }

    static let flight = 6.4

    mutating func tick(
        _ seconds: Double, light: CGPoint?, isHeld: Bool, perch spot: (Perch) -> Spot, map: HarbourMap
    ) {
        switch doing {
        case .asleep:
            awake.goal = 0
            stretch.goal = 0
            spread.goal = 0
        case .waking(let time):
            // One eye, then its neck, then its wings.
            awake.goal = time > 0.1 ? 1 : 0.5
            stretch.goal = time > 0.5 ? 1 : 0
            spread.goal = time > 0.75 && time < 1.5 ? 0.6 : 0
            beat = 0.25
            doing = .waking(time + seconds)
            if time > 1.9 { if isCalm { doing = .awake(0) } else { takeOff() } }
        case .awake(let time):
            stretch.goal = time < 1 ? 0.3 : 0.12
            spread.goal = 0
            awake.goal = 1
            if let light, time > 0.5 { facing.goal = light.x < place.x ? -1 : 1 }
            doing = light != nil ? .awake(min(time + seconds, 4)) : .awake(time + seconds)
            if time > 13 { doing = .asleep }
        case .flying(let time):
            fly(time, seconds, light: isHeld ? light : nil, to: spot(perch), map: map)
        }
        if !isFlying {
            let rest = spot(perch)
            place = rest.place
            size = rest.size
            tilt.goal = 0
        }
        spread.tick(seconds, pace: 11, damping: 0.8)
        awake.tick(seconds, pace: 9)
        stretch.tick(seconds, pace: 10, damping: 0.6)
        facing.tick(seconds, pace: 7)
        tilt.tick(seconds, pace: 8, damping: 0.8)
    }

    private mutating func fly(_ time: Double, _ seconds: Double, light: CGPoint?, to goal: Spot, map: HarbourMap) {
        let now = time + seconds, part = min(1, now / Self.flight)
        let way = way(to: goal, map)
        let along = part * part * (3 - 2 * part) * 0.35 + part * 0.65
        let leg = along * Double(way.count - 3), index = min(way.count - 4, Int(leg)), rest = leg - Double(index)
        func curve(_ value: (Spot) -> Double) -> Double { Self.curve(way[index...(index + 3)].map(value), rest) }
        let before = place
        var next = CGPoint(x: curve { $0.place.x }, y: curve { $0.place.y })
        // It looks at his light on its way.
        let ease = 1 - exp(-seconds * 1.6), reach = sin(part * .pi)
        let lookX = light.map { max(-90, min(90, ($0.x - next.x) * 0.45)) } ?? 0
        let lookY = light.map { max(-70, min(70, ($0.y - next.y) * 0.4)) } ?? 0
        aside.dx += (lookX - aside.dx) * ease
        aside.dy += (lookY - aside.dy) * ease
        next.x += aside.dx * reach
        next.y += aside.dy * reach
        place = next
        size = max(0.4, curve(\.size))
        let speed = CGVector(dx: (place.x - before.x) / seconds, dy: (place.y - before.y) / seconds)
        if abs(speed.dx) > 24, part < 0.93 { facing.goal = speed.dx > 0 ? 1 : -1 }
        tilt.goal = max(-0.5, min(0.5, speed.dy / 420))
        // Strong beats up, long glides down, short ones to land.
        let effort = part > 0.86 ? 1.15 : speed.dy < -25 || part < 0.14 ? 1 : 0.42
        beat += seconds * (0.9 + 2.1 * effort)
        spread.goal = part > 0.97 ? 0.25 : 1
        stretch.goal = 0.2
        doing = part >= 1 ? .awake(0) : .flying(now)
        if part >= 1 { hasLanded = true }
    }

    /// Up, out over the hills where it is small, round, and in from above.
    private func way(to goal: Spot, _ map: HarbourMap) -> [Spot] {
        func over(_ across: Double, _ down: Double, _ size: Double) -> Spot {
            Spot(place: CGPoint(x: map.size.width * (0.5 + across * round), y: map.horizon * down), size: size)
        }
        let above = CGPoint(x: goal.place.x + 46 * map.unit, y: goal.place.y - 64 * map.unit)
        return [
            start, start, over(0.18, 0.95, 0.72), over(-0.30, 0.42, 0.46), over(0.10, 0.30, 0.5),
            Spot(place: above, size: goal.size), goal, goal
        ]
    }

    /// Between the two in the middle of four, smoothly past each.
    private static func curve(_ four: [Double], _ part: Double) -> Double {
        let bend = 2 * four[0] - 5 * four[1] + 4 * four[2] - four[3]
        let twist = 3 * four[1] - four[0] - 3 * four[2] + four[3]
        return 0.5 * (2 * four[1] + (four[2] - four[0]) * part + bend * part * part + twist * part * part * part)
    }
}

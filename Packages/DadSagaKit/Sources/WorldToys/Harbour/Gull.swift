import Foundation

/// The gull sleeps on one leg of its evening and flies the other. His light wakes it; it flies where it likes.
struct Gull {
    enum Perch: CaseIterable { case post, lantern, boat, dad }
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

    private var doing = Doing.asleep
    private var from = (place: CGPoint.zero, size: 1.0)
    private var aside = CGVector.zero
    private var round = 1.0

    var isFlying: Bool { if case .flying = doing { true } else { false } }

    mutating func settle(on perch: Perch, at spot: (place: CGPoint, size: Double)) {
        self.perch = perch
        place = spot.place
        size = spot.size
        spread = HarbourSpring()
        doing = .asleep
    }

    /// The light is near it.
    mutating func notice() { if case .asleep = doing { doing = .waking(0) } }

    /// Touched: off at once.
    mutating func startle(by point: CGPoint) {
        guard !isFlying else {
            // In the air it only turns a somersault of joy.
            tilt.speed += 14
            return
        }
        awake.goal = 1
        takeOff()
    }

    private mutating func takeOff() {
        from = (place, size)
        aside = .zero
        round = -round
        let next = Perch.allCases.firstIndex(of: perch) ?? 0
        perch = Perch.allCases[(next + 1) % Perch.allCases.count]
        doing = .flying(0)
    }

    static let flight = 6.4

    mutating func tick(
        _ dt: Double, light: CGPoint?, isHeld: Bool, perch spot: (Perch) -> (place: CGPoint, size: Double), map: HarbourMap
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
            doing = .waking(time + dt)
            if time > 1.9 { takeOff() }
        case .awake(let time):
            stretch.goal = time < 1 ? 0.3 : 0.12
            spread.goal = 0
            awake.goal = 1
            if let light, time > 0.5 { facing.goal = light.x < place.x ? -1 : 1 }
            doing = light != nil ? .awake(min(time + dt, 4)) : .awake(time + dt)
            if time > 13 { doing = .asleep }
        case .flying(let time):
            fly(time, dt, light: isHeld ? light : nil, to: spot(perch), map: map)
        }
        if !isFlying {
            let rest = spot(perch)
            place = rest.place
            size = rest.size
            tilt.goal = 0
        }
        spread.tick(dt, pace: 11, damping: 0.8)
        awake.tick(dt, pace: 9)
        stretch.tick(dt, pace: 10, damping: 0.6)
        facing.tick(dt, pace: 7)
        tilt.tick(dt, pace: 8, damping: 0.8)
    }

    private mutating func fly(
        _ time: Double, _ dt: Double, light: CGPoint?, to goal: (place: CGPoint, size: Double), map: HarbourMap
    ) {
        let now = time + dt, part = min(1, now / Self.flight)
        let wide = map.size.width, u = map.unit
        // Up, out over the hills where it is small, round, and in from above.
        let way: [(CGPoint, Double)] = [
            (from.place, from.size), (from.place, from.size),
            (CGPoint(x: wide * (0.5 + 0.18 * round), y: map.horizon * 0.95), 0.72),
            (CGPoint(x: wide * (0.5 - 0.30 * round), y: map.horizon * 0.42), 0.46),
            (CGPoint(x: wide * (0.5 + 0.10 * round), y: map.horizon * 0.30), 0.5),
            (CGPoint(x: goal.place.x + 46 * u, y: goal.place.y - 64 * u), goal.size),
            (goal.place, goal.size), (goal.place, goal.size)
        ]
        let along = part * part * (3 - 2 * part) * 0.35 + part * 0.65
        let at = along * Double(way.count - 3), index = min(way.count - 4, Int(at)), t = at - Double(index)
        func curve(_ a: Double, _ b: Double, _ c: Double, _ d: Double) -> Double {
            0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
        }
        let before = place
        var next = CGPoint(
            x: curve(way[index].0.x, way[index + 1].0.x, way[index + 2].0.x, way[index + 3].0.x),
            y: curve(way[index].0.y, way[index + 1].0.y, way[index + 2].0.y, way[index + 3].0.y)
        )
        // It looks at his light on its way.
        let ease = 1 - exp(-dt * 1.6), reach = sin(part * .pi)
        let dx = light.map { max(-90, min(90, ($0.x - next.x) * 0.45)) } ?? 0
        let dy = light.map { max(-70, min(70, ($0.y - next.y) * 0.4)) } ?? 0
        aside.dx += (dx - aside.dx) * ease
        aside.dy += (dy - aside.dy) * ease
        next.x += aside.dx * reach
        next.y += aside.dy * reach
        place = next
        size = max(0.4, curve(way[index].1, way[index + 1].1, way[index + 2].1, way[index + 3].1))
        let speed = CGVector(dx: (place.x - before.x) / dt, dy: (place.y - before.y) / dt)
        if abs(speed.dx) > 24, part < 0.93 { facing.goal = speed.dx > 0 ? 1 : -1 }
        tilt.goal = max(-0.5, min(0.5, speed.dy / 420))
        // Strong beats up, long glides down, short ones to land.
        let effort = part > 0.86 ? 1.15 : speed.dy < -25 || part < 0.14 ? 1 : 0.42
        beat += dt * (0.9 + 2.1 * effort)
        spread.goal = part > 0.97 ? 0.25 : 1
        stretch.goal = 0.2
        doing = part >= 1 ? .awake(0) : .flying(now)
        if part >= 1 { hasLanded = true }
    }
}

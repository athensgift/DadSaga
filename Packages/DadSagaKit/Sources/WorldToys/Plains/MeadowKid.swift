import CoreGraphics
import Foundation
import HeroArt

/// The child in the grass. It loves his hand: it looks where it goes, comes after it, pats it and holds on. It lives by
/// itself, and only in its own pose: where it can go, the animals aren't.
@MainActor
struct MeadowKid {
    private(set) var pose = PlainsCrawler()
    /// The grass its body and its hands press.
    private(set) var pushes: [PlainsTurf.Push] = []
    private(set) var isHolding = false

    private enum Doing { case sitting, crawling }
    private enum Whim { case none, patting, laughing, gazing }

    private var doing = Doing.sitting
    private var velocity = CGVector.zero
    private var up = MeadowSpring(1), turn = MeadowSpring(0.3), lookX = MeadowSpring(0), lookY = MeadowSpring(0), lean = MeadowSpring(0)
    private var handX = [MeadowSpring(0), MeadowSpring(0)], handY = [MeadowSpring(0), MeadowSpring(0)]
    private var reach = [0.0, 0.0]
    private var grip = 0.0
    private var laughLeft = 0.0
    private var laugh = 0.0
    private var time = 0.0
    private var eager = 0.0
    private var calm = 0.0
    private var patting = 0.0
    private var pats = 0
    private var side = -1.0
    private var blink = 2.0
    private var whim = Whim.none
    private var whimTime = 0.0
    private var sinceTickle = 1.0
    /// Where he touched last: it goes there, also when he has let go.
    private var called: (point: CGPoint, left: Double)?

    mutating func settle(in turf: PlainsTurf) {
        let size = turf.size, top = PlainsTurf.top(in: size)
        pose.place = CGPoint(x: size.width * 0.6, y: top + (size.height - top) * 0.5)
        velocity = .zero
        doing = .sitting
        isHolding = false
        for index in 0..<2 {
            handX[index] = MeadowSpring(pose.place.x)
            handY[index] = MeadowSpring(pose.place.y)
        }
    }

    /// He touched there and let go: it comes to see.
    mutating func call(to point: CGPoint, _ turf: PlainsTurf) {
        whim = .none
        whimTime = 0
        guard !isOn(point, scale(turf)) else {
            laughLeft = max(laughLeft, 1.1)
            called = nil
            return
        }
        called = (point, 6)
        laughLeft = max(laughLeft, 0.5)
    }

    /// How large it is where it sits.
    func scale(_ turf: PlainsTurf) -> Double { PlainsCrawler.size * turf.scale(at: pose.place.y) }

    mutating func tick(_ dt: Double, finger: Meadow.Touch?, critters: [PlainsCritter], turf: PlainsTurf, tap: (Tap) -> Void) {
        time += dt
        let size = scale(turf)
        var goal: CGPoint?
        var focus = CGPoint(x: pose.place.x, y: pose.place.y - 40 * size)
        var wanted = [CGPoint?](repeating: nil, count: 2)
        var start = 34.0

        if let finger {
            focus = finger.point
            called = nil
            whim = .none
            whimTime = 0
            if isOn(finger.point, size), !isHolding, doing == .sitting {
                tickle(dt, finger, tap)
                let hand = finger.point.x < pose.place.x ? 0 : 1
                wanted[hand] = finger.point
            } else {
                (goal, wanted, start) = follow(finger, size, dt, tap)
            }
        } else {
            isHolding = false
            pats = 0
            patting = 0
            (goal, focus, wanted) = live(dt, critters, size, focus)
        }
        move(dt, goal: goal.map { clamp($0, turf, critters) }, start: start, finger: finger, critters: critters, size)
        feelings(dt, focus: focus, size)
        arms(dt, wanted, size, isPatting: whim == .patting)
        show(size)
    }

    private func isOn(_ point: CGPoint, _ size: Double) -> Bool {
        hypot((point.x - pose.place.x) / (21 * size), (point.y - pose.place.y + 40 * size) / (39 * size)) < 1
    }

    // MARK: His hand

    private mutating func tickle(_ dt: Double, _ finger: Meadow.Touch, _ tap: (Tap) -> Void) {
        laughLeft = max(laughLeft, 0.7)
        sinceTickle += dt
        if sinceTickle > 0.17, finger.speed > 15 || finger.time < 0.1 {
            sinceTickle = 0
            tap(.soft(0.6))
        }
    }

    private mutating func follow(
        _ finger: Meadow.Touch, _ size: Double, _ dt: Double, _ tap: (Tap) -> Void
    ) -> (CGPoint?, [CGPoint?], Double) {
        // Beside the hand, on the side it is on already.
        let across = pose.place.x - finger.point.x
        if abs(across) > 16 * size { side = across < 0 ? -1 : 1 }
        let goal = CGPoint(x: finger.point.x + side * 40 * size, y: finger.point.y + 8 * size)
        var wanted = [CGPoint?](repeating: nil, count: 2)
        let hand = side < 0 ? 1 : 0
        // Its hand beside his fingertip, where he sees it.
        let hold = CGPoint(x: finger.point.x + side * 9 * size, y: finger.point.y - 5 * size)
        let shoulder = CGPoint(x: pose.place.x - side * 12 * size, y: pose.place.y - 28 * size)
        let far = meadowGap(hold, shoulder)
        if isHolding, far > 50 * size {
            // Too quick for it: it lets go, and laughs.
            isHolding = false
            pats = 0
            laughLeft = 0.8
        }
        let canReach = far < 39 * size && (finger.speed < 170 || isHolding)
        if canReach {
            wanted[hand] = hold
            if !isHolding, doing == .sitting, reach[hand] > 0.8 {
                let before = patting
                patting += dt / 0.34
                if Int(patting) > Int(before) {
                    pats += 1
                    tap(.soft(0.7))
                    if pats >= 4 {
                        isHolding = true
                        laughLeft = 1.3
                        tap(.medium(0.5))
                    }
                }
                wanted[hand]?.y -= abs(sin(patting * .pi)) * 11 * size
            }
        } else if !isHolding {
            patting = 0
            pats = 0
        }
        return (goal, wanted, isHolding ? 12 : 30)
    }

    // MARK: By itself

    private mutating func live(
        _ dt: Double, _ critters: [PlainsCritter], _ size: Double, _ ahead: CGPoint
    ) -> (CGPoint?, CGPoint, [CGPoint?]) {
        var wanted = [CGPoint?](repeating: nil, count: 2)
        if let (point, left) = called {
            let side = pose.place.x < point.x ? -1.0 : 1
            let goal = CGPoint(x: point.x + side * 40 * size, y: point.y + 8 * size)
            called = left > dt ? (point, left - dt) : nil
            if doing == .sitting, up.at > 0.8, left < 5.4 {
                // There, or as near as it can be: it pats the grass he stroked.
                called = nil
                whim = .patting
                whimTime = 0
            }
            return (goal, point, wanted)
        }
        // The hedgehog it only watches: that one is busy.
        if let busy = critters.first(where: { $0.kind == .hedgehog && $0.shown > 0.4 }) {
            whim = .none
            return (nil, CGPoint(x: busy.ground.x, y: busy.ground.y - 14), wanted)
        }
        let near = critters.filter { $0.shown > 0.6 }.min { meadowGap($0.ground, pose.place) < meadowGap($1.ground, pose.place) }
        if let near {
            whim = .none
            whimTime = 0
            let point = CGPoint(x: near.ground.x, y: near.ground.y - near.height)
            let across = pose.place.x - near.ground.x
            let from = across < 0 ? -1.0 : 1
            // Close enough to point at it, never to take it.
            let goal = CGPoint(x: near.ground.x + from * 92 * size, y: near.ground.y + 10)
            if doing == .sitting, up.at > 0.6, meadowGap(goal, pose.place) < 60 || near.height > 30 { wanted[from < 0 ? 1 : 0] = point }
            return (near.height > 140 ? nil : goal, point, wanted)
        }
        whimTime += dt
        var focus = ahead
        switch whim {
        case .none:
            focus.y -= 4
            if whimTime > 1.5 {
                whimTime = 0
                whim = [.patting, .laughing, .gazing][Int(time * 7.3) % 3]
            }
        case .patting:
            focus = CGPoint(x: pose.place.x + sin(whimTime * 2) * 20, y: pose.place.y + 10)
            if whimTime > 2.1 { end() }
            for index in 0..<2 {
                let side = index == 0 ? -1.0 : 1, beat = whimTime * 8 + Double(index) * .pi
                wanted[index] = CGPoint(x: pose.place.x + side * 27 * size, y: pose.place.y - (5 + 10 * max(0, sin(beat))) * size)
            }
        case .laughing:
            laughLeft = max(laughLeft, 0.2)
            if whimTime > 1.2 { end() }
        case .gazing:
            focus = CGPoint(x: pose.place.x + 70, y: pose.place.y - 190)
            if whimTime > 1.8 { end() }
        }
        return (nil, focus, wanted)
    }

    private mutating func end() {
        whim = .none
        whimTime = 0
    }

    // MARK: Getting there

    private func clamp(_ goal: CGPoint, _ turf: PlainsTurf, _ critters: [PlainsCritter]) -> CGPoint {
        let size = turf.size, top = PlainsTurf.top(in: size)
        var goal = CGPoint(x: min(size.width - 34, max(34, goal.x)), y: min(size.height - 26, max(top + 58, goal.y)))
        // Never on the hedgehog's way.
        if let busy = critters.first(where: { $0.kind == .hedgehog }) {
            let keep = 92.0
            goal.y = pose.place.y < busy.ground.y ? min(goal.y, busy.ground.y - keep) : max(goal.y, busy.ground.y + keep)
        }
        return goal
    }

    private mutating func move(_ dt: Double, goal: CGPoint?, start: Double, finger: Meadow.Touch?, critters: [PlainsCritter], _ size: Double) {
        var wish = CGVector.zero
        if let goal {
            let dx = goal.x - pose.place.x, dy = goal.y - pose.place.y, far = hypot(dx, dy)
            switch doing {
            case .sitting:
                // A quick hand it only watches, laughing, until it slows down.
                eager = far > start ? eager + dt * (finger.map { $0.speed > 420 ? 0.5 : 1 } ?? (called == nil ? 0.5 : 1)) : 0
                if (finger?.speed ?? 0) > 420 { laughLeft = max(laughLeft, 0.25) }
                if eager > (isHolding ? 0.02 : 0.14) {
                    doing = .crawling
                    calm = 0
                }
            case .crawling:
                let pace = min((called == nil && finger == nil ? 62 : 104) * size, far * 4) * min(1, max(0, (0.85 - up.at) / 0.5))
                if far > 2 { wish = CGVector(dx: dx / far * pace, dy: dy / far * pace) }
                calm = far < 11 && (finger?.speed ?? 0) < 45 ? calm + dt : 0
                if calm > 0.28 { sit() }
            }
        } else if doing == .crawling {
            calm += dt
            if calm > 0.35 { sit() }
        }
        let ease = 1 - exp(-dt * 7)
        velocity.dx += (wish.dx - velocity.dx) * ease
        velocity.dy += (wish.dy - velocity.dy) * ease
        // An animal on the ground is never within its reach: it stops before it.
        for critter in critters where critter.kind != .butterfly && critter.height < 70 {
            let dx = pose.place.x - critter.ground.x, dy = pose.place.y - critter.ground.y, far = max(1, hypot(dx, dy))
            let inwards = (velocity.dx * dx + velocity.dy * dy) / far
            guard far < 88 * size / 1.5 + 22, inwards < 0 else { continue }
            velocity.dx -= inwards * dx / far
            velocity.dy -= inwards * dy / far
            // Round it, if he is calling from the other side.
            if let goal, hypot(goal.x - critter.ground.x, goal.y - critter.ground.y) > far {
                let turn = (goal.x - pose.place.x) * -dy + (goal.y - pose.place.y) * dx < 0 ? -1.0 : 1
                velocity.dx += turn * dy / far * inwards
                velocity.dy -= turn * dx / far * inwards
            }
        }
        pose.place.x += velocity.dx * dt
        pose.place.y += velocity.dy * dt
        let speed = hypot(velocity.dx, velocity.dy)
        pose.stride += speed * dt / (31 * size)
        pose.going += (min(1, speed / 26) - pose.going) * (1 - exp(-dt * 10))
        up.pull(to: doing == .sitting ? 1 : 0, tight: doing == .sitting ? 10 : 11, firm: doing == .sitting ? 0.62 : 0.85, dt)
        let facing = velocity.dx < 0 ? -1.0 : 1
        let wishTurn: Double = if doing == .crawling {
            // Towards us or away from us it shows less of its side.
            speed > 8 ? facing * max(0.5, min(1, abs(velocity.dx) / speed * 1.3)) : (turn.at < 0 ? -0.8 : 0.8)
        } else { lookX.at * 0.7 }
        turn.pull(to: wishTurn, tight: 9, firm: 0.9, dt)
    }

    private mutating func sit() {
        doing = .sitting
        eager = 0
        calm = 0
        laughLeft = max(laughLeft, 0.7)
    }

    // MARK: Its face and its hands

    private mutating func feelings(_ dt: Double, focus: CGPoint, _ size: Double) {
        let head = CGPoint(x: pose.place.x, y: pose.place.y - 50 * size)
        let dx = (focus.x - head.x) / 105, dy = (focus.y - head.y) / 105, long = max(1, hypot(dx, dy))
        lookX.pull(to: dx / long, tight: 16, firm: 0.85, dt)
        lookY.pull(to: dy / long, tight: 16, firm: 0.85, dt)
        laughLeft = max(0, laughLeft - dt)
        laugh += ((laughLeft > 0 ? 1 : 0) - laugh) * (1 - exp(-dt * (laughLeft > 0 ? 11 : 4)))
        blink -= dt
        if blink < -0.16 { blink = 1.8 + (time * 1.7).truncatingRemainder(dividingBy: 2.6) }
        pose.eyes = blink < 0 ? abs(blink + 0.08) / 0.08 : 1
        pose.laugh = laugh
        pose.bounce = sin(time * 13)
    }

    private mutating func arms(_ dt: Double, _ wanted: [CGPoint?], _ size: Double, isPatting: Bool) {
        var pull = 0.0
        for index in 0..<2 {
            if let wish = wanted[index] {
                if reach[index] < 0.02 {
                    handX[index] = MeadowSpring(wish.x)
                    handY[index] = MeadowSpring(wish.y)
                }
                handX[index].pull(to: wish.x, tight: 30, firm: 0.85, dt)
                handY[index].pull(to: wish.y, tight: 30, firm: 0.85, dt)
                if !isPatting { pull += max(-1, min(1, (wish.x - pose.place.x) / (45 * size))) }
            }
            let ease = 1 - exp(-dt * (wanted[index] == nil ? 7 : 9))
            reach[index] += ((wanted[index] == nil ? 0 : 1) - reach[index]) * ease
            // On all fours it needs the other hand to stand on; the grass is never in its hands.
            pose.hands[index] = CGPoint(x: handX[index].at, y: handY[index].at)
        }
        lean.pull(to: pull * 8, tight: 8, firm: 0.6, dt)
        grip += ((isHolding ? 1 : 0) - grip) * (1 - exp(-dt * 12))
    }

    private mutating func show(_ size: Double) {
        pose.up = up.at
        pose.turn = max(-1, min(1, turn.at))
        pose.look = CGVector(dx: max(-1, min(1, lookX.at)), dy: max(-1, min(1, lookY.at)))
        pose.lean = lean.at + pose.bounce * laugh * 1.4
        pose.reach = reach
        pose.grip = grip
        let speed = hypot(velocity.dx, velocity.dy)
        pushes = [.init(from: pose.place, to: pose.place, velocity: velocity, radius: 46, strength: 0.6, shedsDew: speed > 12)]
        if whim == .patting {
            for index in 0..<2 where pose.hands[index].y > pose.place.y - 8 * size {
                pushes.append(.init(from: pose.hands[index], to: pose.hands[index], radius: 17, strength: 0.9, shedsDew: true))
            }
        }
    }
}

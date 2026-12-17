import CoreGraphics
import Foundation
import HeroArt

/// How it gets there, and its face and hands on the way.
extension MeadowKid {
    // MARK: Getting there

    /// On the grass, and never on the hedgehog's way.
    func clamp(_ goal: CGPoint, _ turf: PlainsTurf, _ critters: [PlainsCritter]) -> CGPoint {
        var goal = goal
        if let busy = critters.first(where: { $0.kind == .hedgehog }) {
            let keep = 92.0
            goal.y = pose.place.y < busy.ground.y ? min(goal.y, busy.ground.y - keep) : max(goal.y, busy.ground.y + keep)
        }
        return Self.onTheGrass(goal, turf)
    }

    /// Where the whole child is in the picture, at any width.
    static func onTheGrass(_ place: CGPoint, _ turf: PlainsTurf) -> CGPoint {
        let size = turf.size, top = PlainsTurf.top(in: size)
        let y = min(size.height - 26, max(top + 58, place.y))
        let side = PlainsCrawler.widest * PlainsCrawler.size * turf.scale(at: y)
        return CGPoint(x: min(size.width - side, max(side, place.x)), y: y)
    }

    /// Who is on the ground and so near that the child must stop before it.
    static func isInTheWay(_ critter: PlainsCritter) -> Bool { critter.kind != .butterfly && critter.height < 70 }

    mutating func move(
        _ seconds: Double, _ wish: Wish, finger: Meadow.Touch?, critters: [PlainsCritter], _ turf: PlainsTurf
    ) {
        let size = scale(turf)
        let pull = pull(seconds, wish, finger, size)
        let ease = 1 - exp(-seconds * 7)
        velocity.dx += (pull.dx - velocity.dx) * ease
        velocity.dy += (pull.dy - velocity.dy) * ease
        keepOff(critters, goal: wish.goal, size)
        let next = stopped(
            CGPoint(x: pose.place.x + velocity.dx * seconds, y: pose.place.y + velocity.dy * seconds), critters, size, turf
        )
        // Between an animal and the edge, it stays where it is.
        let keep = (PlainsCrawler.reach + 6) * size
        if !critters.contains(where: { Self.isInTheWay($0) && meadowGap(next, $0.ground) < keep - 0.01 }) { pose.place = next }
        let speed = hypot(velocity.dx, velocity.dy)
        pose.stride += speed * seconds / (31 * size)
        pose.going += (min(1, speed / 26) - pose.going) * (1 - exp(-seconds * 10))
        let sits = doing == .sitting
        rise.pull(to: sits ? 1 : 0, tight: sits ? 10 : 11, firm: sits ? 0.62 : 0.85, seconds)
        turn.pull(to: wantedTurn(speed), tight: 9, firm: 0.9, seconds)
    }

    /// The way it wants to go now; it also sets out and sits down.
    private mutating func pull(_ seconds: Double, _ wish: Wish, _ finger: Meadow.Touch?, _ size: Double) -> CGVector {
        guard let goal = wish.goal else {
            if doing == .crawling {
                calm += seconds
                if calm > 0.35 { sit() }
            }
            return .zero
        }
        let across = goal.x - pose.place.x, down = goal.y - pose.place.y, far = hypot(across, down)
        let quick = finger?.speed ?? 0
        guard doing == .crawling else {
            // A quick hand it only watches, laughing, until it slows down.
            let pace = finger == nil ? (isCalled ? 1 : 0.5) : (quick > 420 ? 0.5 : 1)
            eager = far > wish.start ? eager + seconds * pace : 0
            if quick > 420 { laughLeft = max(laughLeft, 0.25) }
            if eager > (isHolding ? 0.02 : 0.14) {
                doing = .crawling
                calm = 0
            }
            return .zero
        }
        let top = (!isCalled && finger == nil ? 62 : 104) * size
        let pace = min(top, far * 4) * min(1, max(0, (0.85 - rise.value) / 0.5))
        calm = far < 11 && quick < 45 ? calm + seconds : 0
        if calm > 0.28 { sit() }
        return far > 2 ? CGVector(dx: across / far * pace, dy: down / far * pace) : .zero
    }

    /// An animal on the ground is never within its reach: it stops before it.
    private mutating func keepOff(_ critters: [PlainsCritter], goal: CGPoint?, _ size: Double) {
        for critter in critters where Self.isInTheWay(critter) {
            let across = pose.place.x - critter.ground.x, down = pose.place.y - critter.ground.y
            let far = max(1, hypot(across, down))
            let inwards = (velocity.dx * across + velocity.dy * down) / far
            guard far < 88 * size / 1.5 + 22, inwards < 0 else { continue }
            velocity.dx -= inwards * across / far
            velocity.dy -= inwards * down / far
            // Round it, if he is calling from the other side.
            if let goal, hypot(goal.x - critter.ground.x, goal.y - critter.ground.y) > far {
                let turn = (goal.x - pose.place.x) * -down + (goal.y - pose.place.y) * across < 0 ? -1.0 : 1
                velocity.dx += turn * down / far * inwards
                velocity.dy -= turn * across / far * inwards
            }
        }
    }

    /// However it is pushed and pulled, it stays on the grass and never comes within its reach of an animal on the ground
    /// (ADR-0140): it stops at the edge.
    private func stopped(_ place: CGPoint, _ critters: [PlainsCritter], _ size: Double, _ turf: PlainsTurf) -> CGPoint {
        var place = place
        for critter in critters where Self.isInTheWay(critter) {
            let keep = (PlainsCrawler.reach + 6) * size, ground = critter.ground, far = meadowGap(place, ground)
            guard far < keep else { continue }
            let away = far > 0.01
                ? CGVector(dx: (place.x - ground.x) / far, dy: (place.y - ground.y) / far) : CGVector(dx: 1, dy: 0)
            place = CGPoint(x: ground.x + away.dx * keep, y: ground.y + away.dy * keep)
        }
        return Self.onTheGrass(place, turf)
    }

    private func wantedTurn(_ speed: Double) -> Double {
        guard doing == .crawling else { return lookX.value * 0.7 }
        guard speed > 8 else { return turn.value < 0 ? -0.8 : 0.8 }
        // Towards us or away from us it shows less of its side.
        return (velocity.dx < 0 ? -1.0 : 1) * max(0.5, min(1, abs(velocity.dx) / speed * 1.3))
    }

    private mutating func sit() {
        doing = .sitting
        eager = 0
        calm = 0
        laughLeft = max(laughLeft, 0.7)
    }

    // MARK: Its face and its hands

    mutating func feelings(_ seconds: Double, focus: CGPoint, _ size: Double) {
        let head = CGPoint(x: pose.place.x, y: pose.place.y - 50 * size)
        let across = (focus.x - head.x) / 105, down = (focus.y - head.y) / 105, long = max(1, hypot(across, down))
        lookX.pull(to: across / long, tight: 16, firm: 0.85, seconds)
        lookY.pull(to: down / long, tight: 16, firm: 0.85, seconds)
        laughLeft = max(0, laughLeft - seconds)
        laugh += ((laughLeft > 0 ? 1 : 0) - laugh) * (1 - exp(-seconds * (laughLeft > 0 ? 11 : 4)))
        blink -= seconds
        if blink < -0.16 { blink = 1.8 + (time * 1.7).truncatingRemainder(dividingBy: 2.6) }
        pose.eyes = blink < 0 ? abs(blink + 0.08) / 0.08 : 1
        pose.laugh = laugh
        pose.bounce = isCalm ? 0 : sin(time * 13)
    }

    mutating func arms(_ seconds: Double, _ wanted: [CGPoint?], _ size: Double) {
        var pull = 0.0
        for index in 0..<2 {
            if let wish = wanted[index] {
                if reach[index] < 0.02 {
                    handX[index] = MeadowSpring(wish.x)
                    handY[index] = MeadowSpring(wish.y)
                }
                handX[index].pull(to: wish.x, tight: 30, firm: 0.85, seconds)
                handY[index].pull(to: wish.y, tight: 30, firm: 0.85, seconds)
                if whim != .patting { pull += max(-1, min(1, (wish.x - pose.place.x) / (45 * size))) }
            }
            let ease = 1 - exp(-seconds * (wanted[index] == nil ? 7 : 9))
            reach[index] += ((wanted[index] == nil ? 0 : 1) - reach[index]) * ease
            // On all fours it needs the other hand to stand on; the grass is never in its hands.
            pose.hands[index] = CGPoint(x: handX[index].value, y: handY[index].value)
        }
        lean.pull(to: pull * 8, tight: 8, firm: 0.6, seconds)
        grip += ((isHolding ? 1 : 0) - grip) * (1 - exp(-seconds * 12))
    }

    mutating func show(_ size: Double) {
        pose.sitting = rise.value
        pose.turn = max(-1, min(1, turn.value))
        pose.look = CGVector(dx: max(-1, min(1, lookX.value)), dy: max(-1, min(1, lookY.value)))
        pose.lean = lean.value + pose.bounce * laugh * 1.4
        pose.reach = reach
        pose.grip = grip
        let speed = hypot(velocity.dx, velocity.dy)
        pushes = [.init(
            from: pose.place, to: pose.place, velocity: velocity, radius: 46, strength: 0.6, shedsDew: speed > 12
        )]
        guard whim == .patting else { return }
        for index in 0..<2 where pose.hands[index].y > pose.place.y - 8 * size {
            pushes.append(.init(from: pose.hands[index], to: pose.hands[index], radius: 17, strength: 0.9, shedsDew: true))
        }
    }
}

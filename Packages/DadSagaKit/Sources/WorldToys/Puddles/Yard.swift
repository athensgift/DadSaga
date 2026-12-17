import CoreGraphics
import HeroArt
import Observation

/// The yard with no words, no steps and no end: every touch answers at once, and the rain fills the puddles again.
/// Safe as ADR-0143 §5 has it: always side by side, on the house side of the fence, the goat on its own.
@MainActor @Observable
final class Yard: Toy {
    typealias Spot = NoLandYard.Spot

    enum Feel { case touch, step, count(Int), land(Int), goat, shake }

    private func feel(_ feel: Feel) {
        switch feel {
        case .touch: tap(.light(0.45))
        case .step: tap(.soft(0.3))
        case .count(let count): tap(.medium(0.4 + 0.2 * Double(count)))
        case .land(1): tap(.soft(0.8))
        case .land(2): tap(.medium(0.9))
        case .land: tap(.heavy(1))
        case .goat: tap(.heavy(0.9))
        case .shake: tap(.light(0.7))
        }
    }

    /// What is drawn, the one thing the picture reads.
    private(set) var scene: NoLandStamping
    /// Water thrown at the screen.
    private(set) var thrown: (id: Int, strength: Int)?
    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    @ObservationIgnored var isCalm = false

    private struct Hop { let from, to: Spot, seconds: Double, strength: Int; var time = 0.0 }
    private struct Finger { let start: CGPoint; var point: CGPoint; var held = 0.0; var hasMoved = false; var counted = 0 }
    private enum Goat { case calm, shaking(Double), going(Double), back(Double) }

    @ObservationIgnored private var place = Spot(x: 0.36, y: 0.2)
    @ObservationIgnored private var speed = CGVector.zero
    @ObservationIgnored private var hop: Hop?
    /// Tapped while in the air: they go on from where they land.
    @ObservationIgnored private var next: (Spot, Int)?
    @ObservationIgnored private var finger: Finger?
    /// Seconds since they landed, and whether it was in water.
    @ObservationIgnored private var landed = (time: 9.0, isWet: false)
    /// Where his finger left the picture: they run on to it.
    @ObservationIgnored private var goal: Spot?
    @ObservationIgnored private var sinceWashed = 0.0
    @ObservationIgnored private var steps = 0.0
    @ObservationIgnored private var side = 1.0
    @ObservationIgnored private var sinceWalkSplash = 9.0
    @ObservationIgnored private var idle = 1.5
    @ObservationIgnored private var goat = Goat.calm
    @ObservationIgnored private var goatWetness = 0
    @ObservationIgnored private var goatDries = 0.0
    @ObservationIgnored private var lastID = 0

    init() {
        scene = NoLandStamping(
            puddles: [
                .init(spot: Spot(x: 0.2, y: 0.4), size: 2, fill: 1), .init(spot: Spot(x: 0.62, y: 0.46), size: 1, fill: 1),
                .init(spot: Spot(x: 0.8, y: 0.26), size: 2, fill: 1), .init(spot: Spot(x: 0.5, y: 0.1), size: 3, fill: 1),
                .init(spot: Spot(x: 0.12, y: 0.08), size: 1, fill: 1)
            ],
            child: Spot(x: 0.36, y: 0.2), pair: .standing, goat: .watching, coat: .spots, boots: [.frogs, .stripes]
        )
        scene.across = 1
        // Small enough to see the puddles and the goat past him.
        scene.figures = 0.8
    }

    // MARK: His finger, in the canvas's units

    func touch(at point: CGPoint) {
        idle = 0
        guard var finger else {
            goal = nil
            self.finger = Finger(start: point, point: point)
            feel(.touch)
            return
        }
        finger.point = point
        if hypot(point.x - finger.start.x, point.y - finger.start.y) > (finger.held > 0.3 ? 30 : 11) { finger.hasMoved = true }
        self.finger = finger
    }

    func lift() {
        guard let finger else { return }
        self.finger = nil
        guard !finger.hasMoved else {
            goal = NoLandYard.spot(at: finger.point)
            return
        }
        // The goat, behind its fence, has a puddle of its own.
        if finger.start.y < 166, finger.start.x > 245 { return goatHops() }
        go(to: NoLandYard.spot(at: finger.start), strength: 1 + finger.counted)
    }

    /// The system took the touch away.
    func lose() { finger = nil }

    private func go(to wish: Spot, strength: Int) {
        // Near a puddle means into it.
        let puddle = scene.puddles.min { away($0.spot, wish) < away($1.spot, wish) }
        let to = puddle.flatMap { holds($0, wish, by: 1.35) ? $0.spot : nil } ?? Spot(x: min(0.9, max(0.1, wish.x)), y: wish.y)
        if hop != nil { next = (to, strength) } else { jump(to: to, strength) }
    }

    private func jump(to: Spot, _ strength: Int) {
        hop = Hop(from: place, to: to, seconds: 0.3 + min(0.22, away(place, to) * 0.35) + Double(strength - 1) * 0.07, strength: strength)
        speed = .zero
    }

    // MARK: Time

    func tick(_ seconds: Double) {
        let dt = min(seconds, 1 / 20)
        var next = scene
        idle += dt
        sinceWalkSplash += dt
        landed.time += dt
        count(dt)
        if hop != nil { fly(dt, &next) } else { walk(dt, &next) }
        for index in next.puddles.indices {
            // Full again in about a quarter of a minute.
            next.puddles[index].fill = min(1, next.puddles[index].fill + dt * 0.07)
        }
        for index in next.waters.indices { next.waters[index].progress += dt / 0.75 }
        next.waters.removeAll { $0.progress >= 1 }
        // The rain takes the footprints.
        sinceWashed += dt
        if sinceWashed > 1.1, next.prints.count >= 2 {
            sinceWashed = 0
            next.prints.removeFirst(2)
        }
        follow(dt, &next)
        next.child = place
        next.pair = pair
        // He goes over to the side with room, behind the child, and not at the middle of the yard.
        if place.x > 0.66 { side = -1 } else if place.x < 0.34 { side = 1 }
        let left = side - (next.across ?? side)
        next.across = abs(left) < 0.01 ? side : (next.across ?? side) + left * min(1, dt * 11)
        next.calling = call(next)
        scene = next
    }

    /// He holds: they bend, and it counts up to three in his hand.
    private func count(_ dt: Double) {
        guard var finger, !finger.hasMoved, hop == nil else { return }
        finger.held += dt
        let counted = min(2, Int(max(0, finger.held - 0.05) / 0.42))
        if counted > finger.counted { feel(.count(counted)) }
        finger.counted = counted
        self.finger = finger
    }

    private func fly(_ dt: Double, _ next: inout NoLandStamping) {
        guard var flying = hop else { return }
        flying.time += dt
        let part = min(1, flying.time / flying.seconds)
        place = between(flying.from, flying.to, part)
        hop = flying
        next.jump = 1 + Double(flying.strength - 1) * 0.75
        guard part >= 1 else { return }
        hop = nil
        let wet = next.puddles.firstIndex { holds($0, place, by: 1) }
        landed = (0, wet != nil)
        if let wet {
            splash(in: wet, strength: next.puddles[wet].fill < 0.3 ? 1 : flying.strength, &next)
        } else {
            feel(.step)
            print(&next)
        }
        if let then = self.next {
            self.next = nil
            jump(to: then.0, then.1)
        }
    }

    /// They run after his finger: quick to start, soft to stop.
    private func walk(_ dt: Double, _ next: inout NoLandStamping) {
        var wish = CGVector.zero
        if let finger, finger.hasMoved { goal = NoLandYard.spot(at: finger.point) }
        if let goal {
            let dx = min(0.92, max(0.08, goal.x)) - place.x, dy = goal.y - place.y, left = hypot(dx, dy)
            let pace = min(0.95, left * 6)
            if left < 0.012, finger == nil { self.goal = nil }
            if left > 0.004 { wish = CGVector(dx: dx / left * pace, dy: dy / left * pace) }
        }
        let ease = 1 - 1 / (1 + dt * 14)
        speed.dx += (wish.dx - speed.dx) * ease
        speed.dy += (wish.dy - speed.dy) * ease
        let going = hypot(speed.dx, speed.dy)
        guard going > 0.02 else { return }
        place = Spot(x: place.x + speed.dx * dt, y: min(0.58, max(0, place.y + speed.dy * dt)))
        let before = Int(steps)
        steps += going * dt / 0.085
        let puddle = next.puddles.firstIndex { holds($0, place, by: 1) }
        if Int(steps) != before {
            if puddle == nil { feel(.step) }
            print(&next)
        }
        // Every couple of steps in the water, and at once on the way in.
        if let puddle, sinceWalkSplash > 0.36 {
            splash(in: puddle, strength: 1, &next)
            sinceWalkSplash = 0
        } else if puddle == nil {
            sinceWalkSplash = max(sinceWalkSplash, 0.3)
        }
    }

    private func print(_ next: inout NoLandStamping) {
        next.prints.append(place)
        // Two at a time, so that the feet left behind stay left and right.
        if next.prints.count > 30 { next.prints.removeFirst(2) }
    }

    private func splash(in puddle: Int, strength: Int, _ next: inout NoLandStamping) {
        lastID += 1
        let spot = next.puddles[puddle].spot
        next.waters.append(.init(id: lastID, spot: strength == 1 ? place : spot, strength: strength))
        if next.waters.count > 5 { next.waters.removeFirst() }
        let size = Double(next.puddles[puddle].size)
        next.puddles[puddle].fill = max(0.08, next.puddles[puddle].fill - Double(strength) * 0.3 / size)
        if strength > 1 { thrown = (lastID, strength) }
        feel(.land(strength))
        // A big one reaches the goat, and so does any at the back.
        if strength == 3 || (strength == 2 && spot.y > 0.35) { wetGoat() }
    }

    // MARK: The goat

    private func wetGoat() {
        switch goat {
        case .calm, .shaking: break
        case .going, .back: return
        }
        goatWetness += 1
        goatDries = 0
        // Enough: now it is its turn.
        if goatWetness >= 3 { goatHops() } else {
            goat = .shaking(0)
            feel(.shake)
        }
    }

    private func goatHops() {
        switch goat {
        case .calm, .shaking: goat = .going(0)
        case .going, .back: break
        }
    }

    private func follow(_ dt: Double, _ next: inout NoLandStamping) {
        goatDries += dt
        next.goatFill = min(1, (next.goatFill ?? 1) + dt * 0.3)
        switch goat {
        case .calm: next.goat = goatWetness > 0 && goatDries < 9 ? .wet(1) : .watching
            if goatDries >= 9 { goatWetness = 0 }
        case .shaking(let time):
            next.goat = .wet(min(0.999, time / 1.5))
            goat = time + dt >= 1.5 ? .calm : .shaking(time + dt)
        case .going(let time):
            let now = time + dt
            next.goat = .goingIn(min(1, now / 1.3))
            if time / 1.3 < 0.4, now / 1.3 >= 0.4 {
                lastID += 1
                thrown = (lastID, 4)
                next.goatFill = 0.5
                // Drawn where its puddle is, behind the fence.
                next.waters.append(.init(id: lastID, spot: Spot(x: 1.045, y: 0.875), strength: 4))
                feel(.goat)
            }
            goat = now >= 1.3 ? .back(0) : .going(now)
        case .back(let time):
            // Out again the way it came.
            next.goat = .goingIn(0.4 * (1 - min(1, time / 0.5)))
            goatWetness = 1
            goatDries = 0
            goat = time + dt >= 0.5 ? .shaking(0) : .back(time + dt)
        }
    }

    // MARK: What is seen

    private var pair: NoLandStamping.Pair {
        if let hop { return .hopping(min(1, hop.time / hop.seconds)) }
        // They give at the knees as they land, and come up laughing.
        if landed.time < 0.13 { return .bending(1 - landed.time / 0.13) }
        if hypot(speed.dx, speed.dy) > 0.05 { return .walking(steps) }
        if landed.isWet, landed.time < 0.6, finger == nil { return .splashing(landed.time / 0.6, strength: 0) }
        if let finger, !finger.hasMoved { return .bending(min(1, 0.35 + finger.held / 1.1)) }
        return .standing
    }

    /// Left alone, the nearest full puddle calls with a ring. No words.
    private func call(_ scene: NoLandStamping) -> (Int, Double)? {
        guard idle > 3, finger == nil, hop == nil else { return nil }
        // Not one the two of them hide.
        func isHidden(_ spot: Spot) -> Bool { spot.y > place.y && abs(spot.x - place.x - side * 0.09) < 0.2 }
        let full = scene.puddles.indices.filter {
            let puddle = scene.puddles[$0]
            return puddle.fill > 0.6 && !holds(puddle, place, by: 1) && !isHidden(puddle.spot)
        }
        guard let index = full.min(by: { away(scene.puddles[$0].spot, place) < away(scene.puddles[$1].spot, place) }) else { return nil }
        let part = ((idle - 3) / 1.5).truncatingRemainder(dividingBy: 1)
        return (index, part)
    }

    // MARK: Places

    private func holds(_ puddle: NoLandStamping.Puddle, _ spot: Spot, by more: Double) -> Bool {
        let half = [1: 0.1, 2: 0.135, 3: 0.18][puddle.size, default: 0.13] * more
        return hypot((spot.x - puddle.spot.x) / half, (spot.y - puddle.spot.y) / (half * 0.75)) < 1
    }

    private func away(_ one: Spot, _ other: Spot) -> Double { hypot(one.x - other.x, one.y - other.y) }

    private func between(_ one: Spot, _ other: Spot, _ part: Double) -> Spot {
        Spot(x: one.x + (other.x - one.x) * part, y: one.y + (other.y - one.y) * part)
    }
}

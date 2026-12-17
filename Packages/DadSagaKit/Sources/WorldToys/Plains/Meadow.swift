import CoreGraphics
import Foundation
import HeroArt
import Observation

/// A value that comes to where it is wanted like something on a spring.
struct MeadowSpring {
    var at: Double
    var speed = 0.0

    init(_ at: Double) { self.at = at }

    /// `tight`: how quick, in radians a second. `firm`: 1 stops without passing, less than 1 swings.
    mutating func pull(to wish: Double, tight: Double, firm: Double, _ dt: Double) {
        // In small enough steps to stay steady when a frame comes late.
        let steps = max(1, (dt * tight / 0.35).rounded(.up)), part = dt / steps
        for _ in 0..<Int(steps) {
            speed += ((wish - at) * tight * tight - speed * 2 * firm * tight) * part
            at += speed * part
        }
    }
}

func meadowGap(_ one: CGPoint, _ other: CGPoint) -> Double { hypot(one.x - other.x, one.y - other.y) }

/// The dew in the morning: his finger strokes the grass, and what lives in it answers. No words, no steps, no end.
/// Safe as ADR-0140 has it: nothing to pick up, nothing near a mouth, no animal within the child's reach.
@MainActor @Observable
final class Meadow: Toy {
    /// What is drawn, the one thing the picture reads.
    private(set) var scene = PlainsMeadow.Scene()
    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    @ObservationIgnored var isCalm = false
    @ObservationIgnored let turf = PlainsTurf()
    @ObservationIgnored private(set) var kid = MeadowKid()
    @ObservationIgnored private var life = MeadowLife()

    /// His finger, and how it moves.
    struct Touch {
        var point: CGPoint
        var last: CGPoint
        var velocity = CGVector.zero
        /// Seconds it has been almost still.
        var held = 0.0
        var time = 0.0
        var speed: Double { hypot(velocity.dx, velocity.dy) }
    }

    @ObservationIgnored private var finger: Touch?
    /// Taps too short for a frame: the grass still gives under each.
    @ObservationIgnored private var presses: [(point: CGPoint, left: Double)] = []
    @ObservationIgnored private var sinceLift = 9.0
    @ObservationIgnored private var idle = 2.2
    @ObservationIgnored private var patch: (from: CGPoint, to: CGPoint, time: Double)?
    @ObservationIgnored private var sinceFelt = 1.0
    @ObservationIgnored private var strokedSinceFelt = 0.0
    @ObservationIgnored private var shedSinceFelt = 0
    @ObservationIgnored private var day = 0.9

    func lay(_ screen: CGSize) {
        let unit = PlainsMeadow.unit(in: screen)
        let size = CGSize(width: screen.width / unit, height: screen.height / unit)
        guard size != turf.size, size.width > 10 else { return }
        turf.lay(size)
        kid.settle(in: turf)
        life.clear()
        show()
    }

    // MARK: His finger

    func touch(at point: CGPoint) {
        idle = 0
        guard finger == nil else {
            finger?.point = point
            return
        }
        finger = Touch(point: point, last: point)
        tap(.light(0.5))
        sinceFelt = 0
    }

    func lift() {
        guard let finger else { return }
        self.finger = nil
        sinceLift = 0
        // What he held down swings back, and the meadow with it.
        turf.ripple(at: finger.point, strength: min(1, 0.55 + finger.speed / 900))
        if finger.time < 0.12 { presses.append((finger.point, 0.12)) }
        life.stroke(70)
        kid.call(to: finger.point, turf)
    }

    func lose() { finger = nil }

    // MARK: Time

    func tick(_ seconds: Double) {
        let dt = min(seconds, 1 / 20)
        guard dt > 0, turf.size.width > 10 else { return }
        idle += dt
        sinceLift += dt
        day += dt / 130 * 2 * .pi
        follow(dt)

        var pushes: [PlainsTurf.Push] = []
        if let finger {
            pushes.append(.init(from: finger.last, to: finger.point, velocity: finger.velocity, radius: 50, strength: 1, shedsDew: true))
        }
        for press in presses { pushes.append(.init(from: press.point, to: press.point, radius: 46, strength: 1, shedsDew: true)) }
        for index in presses.indices { presses[index].left -= dt }
        presses.removeAll { $0.left <= 0 }

        kid.tick(dt, finger: finger, critters: life.critters, turf: turf, tap: tap)
        pushes += kid.pushes
        life.tick(dt, finger: finger, kid: kid, turf: turf, tap: tap)
        pushes += life.pushes
        callHim(dt, &pushes)

        let shed = turf.tick(dt, pushes: pushes, child: kid.pose.place, face: kid.pose.face(kid.scale(turf)), faceReach: 30 * kid.scale(turf))
        feel(shed, dt)
        if let point = finger?.point { finger?.last = point }
        shine(dt)
        show()
    }

    private func follow(_ dt: Double) {
        guard var finger else { return }
        finger.time += dt
        let ease = 1 - exp(-dt * 24)
        finger.velocity.dx += ((finger.point.x - finger.last.x) / dt - finger.velocity.dx) * ease
        finger.velocity.dy += ((finger.point.y - finger.last.y) / dt - finger.velocity.dy) * ease
        finger.held = finger.speed < 22 ? finger.held + dt : 0
        life.stroke(meadowGap(finger.point, finger.last))
        self.finger = finger
    }

    /// Grass on a palm: a small tick for every few blades, a fuller one where the dew jumps.
    private func feel(_ shed: Int, _ dt: Double) {
        sinceFelt += dt
        shedSinceFelt += shed
        guard let finger else {
            strokedSinceFelt = 0
            shedSinceFelt = 0
            return
        }
        strokedSinceFelt += meadowGap(finger.point, finger.last)
        guard sinceFelt > 0.045, strokedSinceFelt > 11 else { return }
        if shedSinceFelt > 14 { tap(.light(min(0.75, 0.35 + finger.speed / 1500))) } else { tap(.soft(min(0.65, 0.22 + finger.speed / 1300))) }
        sinceFelt = 0
        strokedSinceFelt = 0
        shedSinceFelt = 0
    }

    /// Left alone, a patch of sun strokes the grass where he could.
    private func callHim(_ dt: Double, _ pushes: inout [PlainsTurf.Push]) {
        guard idle > 3, finger == nil else {
            // It fades from where it is.
            scene.patchShown = max(0, scene.patchShown - dt * 4)
            if scene.patchShown == 0 { patch = nil }
            return
        }
        let size = turf.size, top = PlainsTurf.top(in: size)
        if patch == nil {
            let isLow = kid.pose.place.y < top + (size.height - top) * 0.62
            let y = top + (size.height - top) * (isLow ? 0.84 : 0.3), isRight = kid.pose.place.x < size.width / 2
            let ends = [CGPoint(x: size.width * 0.24, y: y + 14), CGPoint(x: size.width * 0.76, y: y - 10)]
            patch = (ends[isRight ? 0 : 1], ends[isRight ? 1 : 0], 0)
        }
        guard var patch else { return }
        patch.time += dt
        let part = patch.time / 2.3
        // It lands, rests a moment, and strokes.
        let way = min(1, max(0, (part - 0.22) / 0.68)), eased = way * way * (3 - 2 * way)
        scene.patchRing = min(1, patch.time / 0.7)
        let point = CGPoint(x: patch.from.x + (patch.to.x - patch.from.x) * eased, y: patch.from.y + (patch.to.y - patch.from.y) * eased - sin(way * .pi) * 16)
        let last = patch.time > dt * 1.5 ? scene.patch : point
        scene.patch = point
        scene.patchShown = max(0, min(1, part * 9, (1 - part) * 9))
        pushes.append(.init(
            from: last, to: point, velocity: CGVector(dx: (point.x - last.x) / dt, dy: (point.y - last.y) / dt), radius: 50,
            strength: 0.95 * scene.patchShown, shedsDew: false
        ))
        self.patch = part >= 1.25 ? nil : patch
        if part >= 1 { scene.patchShown = 0 }
    }

    private func shine(_ dt: Double) {
        scene.sun = 0.5 - 0.5 * cos(day)
        // Enough spray at once, and the sun makes a small bow in it.
        let wish = min(1, max(0, Double(turf.flying - 50) / 55))
        scene.bowShown += (wish - scene.bowShown) * (1 - exp(-dt * (wish > scene.bowShown ? 2.2 : 0.9)))
        if let finger {
            let ease = scene.bowShown < 0.03 ? 1 : 1 - exp(-dt * 1.6)
            scene.bow.x += (finger.point.x - scene.bow.x) * ease
            scene.bow.y += (finger.point.y - scene.bow.y) * ease
            scene.hand = finger.point
        }
        scene.handShown += ((finger == nil ? 0 : 1) - scene.handShown) * (1 - exp(-dt * (finger == nil ? 7 : 26)))
    }

    private func show() {
        scene.child = kid.pose
        scene.critters = life.critters
    }
}

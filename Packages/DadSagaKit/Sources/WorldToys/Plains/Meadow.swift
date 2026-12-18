import CoreGraphics
import Foundation
import HeroArt
import Observation

/// The dew in the morning: his finger strokes the grass, and what lives in it answers. No words, no steps, no end.
/// Safe as ADR-0140 has it: nothing to pick up, nothing near a mouth, no animal within the child's reach.
@MainActor @Observable
final class Meadow: Toy {
    /// What is drawn, the one thing the picture reads.
    private(set) var scene = PlainsMeadow.Scene()
    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    /// No wind, no sun on the move, no patch of light, and a child that stays where it is until he calls it.
    @ObservationIgnored var isCalm = false {
        didSet {
            turf.isStill = isCalm
            kid.isCalm = isCalm
        }
    }
    @ObservationIgnored let turf: PlainsTurf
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

    /// The patch of sun on its way over the grass.
    private struct Patch {
        let from, end: CGPoint
        var time = 0.0
    }

    @ObservationIgnored private var finger: Touch?
    /// Taps too short for a frame: the grass still gives under each.
    @ObservationIgnored private var presses: [(point: CGPoint, left: Double)] = []
    @ObservationIgnored private var sinceLift = 9.0
    @ObservationIgnored private var idle = 2.2
    @ObservationIgnored private var patch: Patch?
    @ObservationIgnored private var sinceFelt = 1.0
    @ObservationIgnored private var strokedSinceFelt = 0.0
    @ObservationIgnored private var shedSinceFelt = 0
    @ObservationIgnored private var day = 0.9

    init(turf: PlainsTurf = PlainsTurf()) { self.turf = turf }

    /// A new size, as the phone folds or turns: the meadow goes on in it, with everybody where they were.
    func lay(_ screen: CGSize) {
        let unit = PlainsMeadow.unit(in: screen), old = turf.size
        let size = CGSize(width: screen.width / unit, height: screen.height / unit)
        guard size != old, size.width > 10 else { return }
        turf.lay(size)
        if old.width > 10 { move(from: old) } else { kid.settle(in: turf) }
        show()
    }

    private func move(from old: CGSize) {
        func moved(_ point: CGPoint) -> CGPoint { PlainsTurf.moved(point, from: old, to: turf.size) }
        kid.move(from: old, in: turf)
        life.move(from: old, in: turf, child: kid.pose.place)
        if var finger {
            finger.point = moved(finger.point)
            finger.last = finger.point
            finger.velocity = .zero
            self.finger = finger
        }
        for index in presses.indices { presses[index].point = moved(presses[index].point) }
        patch = nil
        scene.patchShown = 0
        scene.hand = moved(scene.hand)
        scene.bow = moved(scene.bow)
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
        let seconds = min(seconds, 1 / 20)
        guard seconds > 0, turf.size.width > 10 else { return }
        idle += seconds
        sinceLift += seconds
        if !isCalm { day += seconds / 130 * 2 * .pi }
        follow(seconds)

        var pushes: [PlainsTurf.Push] = []
        if let finger {
            pushes.append(.init(
                from: finger.last, to: finger.point, velocity: finger.velocity, radius: 50, strength: 1, shedsDew: true
            ))
        }
        for press in presses {
            pushes.append(.init(from: press.point, to: press.point, radius: 46, strength: 1, shedsDew: true))
        }
        for index in presses.indices { presses[index].left -= seconds }
        presses.removeAll { $0.left <= 0 }

        kid.tick(seconds, finger: finger, critters: life.critters, turf: turf, tap: tap)
        pushes += kid.pushes
        life.tick(seconds, MeadowAround(finger: finger, kid: kid, turf: turf, tap: tap))
        pushes += life.pushes
        callHim(seconds, &pushes)

        let size = kid.scale(turf)
        let shed = turf.tick(
            seconds, pushes: pushes, child: kid.pose.place, face: kid.pose.face(size), faceReach: 30 * size
        )
        feel(shed, seconds)
        if let point = finger?.point { finger?.last = point }
        shine(seconds)
        show()
    }

    private func follow(_ seconds: Double) {
        guard var finger else { return }
        finger.time += seconds
        let ease = 1 - exp(-seconds * 24)
        finger.velocity.dx += ((finger.point.x - finger.last.x) / seconds - finger.velocity.dx) * ease
        finger.velocity.dy += ((finger.point.y - finger.last.y) / seconds - finger.velocity.dy) * ease
        finger.held = finger.speed < 22 ? finger.held + seconds : 0
        life.stroke(meadowGap(finger.point, finger.last))
        self.finger = finger
    }

    /// Grass on a palm: a small tick for every few blades, a fuller one where the dew jumps.
    private func feel(_ shed: Int, _ seconds: Double) {
        sinceFelt += seconds
        shedSinceFelt += shed
        guard let finger else {
            strokedSinceFelt = 0
            shedSinceFelt = 0
            return
        }
        strokedSinceFelt += meadowGap(finger.point, finger.last)
        guard sinceFelt > 0.045, strokedSinceFelt > 11 else { return }
        if shedSinceFelt > 14 {
            tap(.light(min(0.75, 0.35 + finger.speed / 1500)))
        } else {
            tap(.soft(min(0.65, 0.22 + finger.speed / 1300)))
        }
        sinceFelt = 0
        strokedSinceFelt = 0
        shedSinceFelt = 0
    }

    /// Left alone, a patch of sun strokes the grass where he could.
    private func callHim(_ seconds: Double, _ pushes: inout [PlainsTurf.Push]) {
        guard idle > 3, finger == nil, !isCalm else {
            // It fades from where it is.
            scene.patchShown = max(0, scene.patchShown - seconds * 4)
            if scene.patchShown == 0 { patch = nil }
            return
        }
        var patch = patch ?? newPatch()
        patch.time += seconds
        let part = patch.time / 2.3
        // It lands, rests a moment, and strokes.
        let way = min(1, max(0, (part - 0.22) / 0.68)), eased = way * way * (3 - 2 * way)
        scene.patchRing = min(1, patch.time / 0.7)
        let point = CGPoint(
            x: patch.from.x + (patch.end.x - patch.from.x) * eased,
            y: patch.from.y + (patch.end.y - patch.from.y) * eased - sin(way * .pi) * 16
        )
        let last = patch.time > seconds * 1.5 ? scene.patch : point
        scene.patch = point
        scene.patchShown = max(0, min(1, part * 9, (1 - part) * 9))
        pushes.append(.init(
            from: last, to: point, velocity: CGVector(dx: (point.x - last.x) / seconds, dy: (point.y - last.y) / seconds),
            radius: 50, strength: 0.95 * scene.patchShown, shedsDew: false
        ))
        self.patch = part >= 1.25 ? nil : patch
        if part >= 1 { scene.patchShown = 0 }
    }

    /// On the side of the grass where the child isn't.
    private func newPatch() -> Patch {
        let size = turf.size, top = PlainsTurf.top(in: size)
        let isLow = kid.pose.place.y < top + (size.height - top) * 0.62
        let y = top + (size.height - top) * (isLow ? 0.84 : 0.3), isRight = kid.pose.place.x < size.width / 2
        let ends = [CGPoint(x: size.width * 0.24, y: y + 14), CGPoint(x: size.width * 0.76, y: y - 10)]
        return Patch(from: ends[isRight ? 0 : 1], end: ends[isRight ? 1 : 0])
    }

    private func shine(_ seconds: Double) {
        scene.sun = 0.5 - 0.5 * cos(day)
        // Enough spray at once, and the sun makes a small bow in it.
        let wish = min(1, max(0, Double(turf.flying - 50) / 55))
        scene.bowShown += (wish - scene.bowShown) * (1 - exp(-seconds * (wish > scene.bowShown ? 2.2 : 0.9)))
        if let finger {
            let ease = scene.bowShown < 0.03 ? 1 : 1 - exp(-seconds * 1.6)
            scene.bow.x += (finger.point.x - scene.bow.x) * ease
            scene.bow.y += (finger.point.y - scene.bow.y) * ease
            scene.hand = finger.point
        }
        let pace = finger == nil ? 7.0 : 26
        scene.handShown += ((finger == nil ? 0 : 1) - scene.handShown) * (1 - exp(-seconds * pace))
    }

    private func show() {
        scene.child = kid.pose
        scene.critters = life.critters
    }
}

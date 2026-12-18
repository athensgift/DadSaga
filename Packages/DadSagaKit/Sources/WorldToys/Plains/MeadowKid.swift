import CoreGraphics
import Foundation
import HeroArt

/// The child in the grass. It loves his hand: it looks where it goes, comes after it, pats it and holds on. It lives by
/// itself, and only in its own pose: where it can go, the animals aren't.
@MainActor
struct MeadowKid {
    enum Doing { case sitting, crawling }
    enum Whim { case none, patting, laughing, gazing }

    /// What it wants in this frame.
    struct Wish {
        /// Where it goes, if anywhere, and how far from there it must be to set out.
        var goal: CGPoint?
        var start = 34.0
        var focus: CGPoint
        /// Where its left and right hands go.
        var hands = [CGPoint?](repeating: nil, count: 2)
    }

    /// Where he touched last: it goes there, also when he has let go.
    private struct Call {
        let point: CGPoint
        var left = 6.0
    }

    /// Reduce Motion: by itself it only looks and laughs.
    var isCalm = false
    var pose = PlainsCrawler()
    /// The grass its body and its hands press.
    var pushes: [PlainsTurf.Push] = []
    private(set) var isHolding = false
    private(set) var whim = Whim.none
    private var whimTime = 0.0
    private var called: Call?
    private var patting = 0.0
    private var pats = 0
    private var side = -1.0
    private var sinceTickle = 1.0

    // How it moves: `MeadowKid+Body.swift`.
    var doing = Doing.sitting
    var velocity = CGVector.zero
    var rise = MeadowSpring(1), turn = MeadowSpring(0.3), lean = MeadowSpring(0)
    var lookX = MeadowSpring(0), lookY = MeadowSpring(0)
    var handX = [MeadowSpring(0), MeadowSpring(0)], handY = [MeadowSpring(0), MeadowSpring(0)]
    var reach = [0.0, 0.0]
    var grip = 0.0
    var laughLeft = 0.0
    var laugh = 0.0
    var time = 0.0
    var eager = 0.0
    var calm = 0.0
    var blink = 2.0
    var isCalled: Bool { called != nil }

    mutating func settle(in turf: PlainsTurf) {
        let size = turf.size, top = PlainsTurf.top(in: size)
        pose.place = Self.onTheGrass(CGPoint(x: size.width * 0.6, y: top + (size.height - top) * 0.5), turf)
        velocity = .zero
        doing = .sitting
        isHolding = false
        for index in 0..<2 {
            handX[index] = MeadowSpring(pose.place.x)
            handY[index] = MeadowSpring(pose.place.y)
        }
    }

    /// The meadow has a new size: it goes on from where it was.
    mutating func move(from old: CGSize, in turf: PlainsTurf) {
        let place = Self.onTheGrass(PlainsTurf.moved(pose.place, from: old, to: turf.size), turf)
        for index in 0..<2 {
            handX[index].value += place.x - pose.place.x
            handY[index].value += place.y - pose.place.y
        }
        pose.place = place
        called = called.map { Call(point: PlainsTurf.moved($0.point, from: old, to: turf.size), left: $0.left) }
    }

    /// He touched there and let go: it comes to see.
    mutating func call(to point: CGPoint, _ turf: PlainsTurf) {
        endWhim()
        guard !isOn(point, scale(turf)) else {
            laughLeft = max(laughLeft, 1.1)
            called = nil
            return
        }
        called = Call(point: point)
        laughLeft = max(laughLeft, 0.5)
    }

    /// How large it is where it sits.
    func scale(_ turf: PlainsTurf) -> Double { PlainsCrawler.size * turf.scale(at: pose.place.y) }

    mutating func tick(
        _ seconds: Double, finger: Meadow.Touch?, critters: [PlainsCritter], turf: PlainsTurf, tap: (Tap) -> Void
    ) {
        time += seconds
        let size = scale(turf)
        var wish = Wish(focus: CGPoint(x: pose.place.x, y: pose.place.y - 40 * size))
        if let finger {
            called = nil
            endWhim()
            if isOn(finger.point, size), !isHolding, doing == .sitting {
                tickle(seconds, finger, tap)
                wish.hands[finger.point.x < pose.place.x ? 0 : 1] = finger.point
            } else {
                follow(finger, size, seconds, &wish, tap)
            }
            wish.focus = finger.point
        } else {
            isHolding = false
            pats = 0
            patting = 0
            live(seconds, critters, size, &wish)
        }
        wish.goal = wish.goal.map { clamp($0, turf, critters) }
        move(seconds, wish, finger: finger, critters: critters, turf)
        feelings(seconds, focus: wish.focus, size)
        arms(seconds, wish.hands, size)
        show(size)
    }

    private func isOn(_ point: CGPoint, _ size: Double) -> Bool {
        hypot((point.x - pose.place.x) / (21 * size), (point.y - pose.place.y + 40 * size) / (39 * size)) < 1
    }

    // MARK: His hand

    private mutating func tickle(_ seconds: Double, _ finger: Meadow.Touch, _ tap: (Tap) -> Void) {
        laughLeft = max(laughLeft, 0.7)
        sinceTickle += seconds
        if sinceTickle > 0.17, finger.speed > 15 || finger.time < 0.1 {
            sinceTickle = 0
            tap(.soft(0.6))
        }
    }

    private mutating func follow(
        _ finger: Meadow.Touch, _ size: Double, _ seconds: Double, _ wish: inout Wish, _ tap: (Tap) -> Void
    ) {
        // Beside the hand, on the side it is on already.
        let across = pose.place.x - finger.point.x
        if abs(across) > 16 * size { side = across < 0 ? -1 : 1 }
        wish.goal = CGPoint(x: finger.point.x + side * 40 * size, y: finger.point.y + 8 * size)
        let hand = side < 0 ? 1 : 0
        // Its hand beside his fingertip, where he sees it.
        var hold = CGPoint(x: finger.point.x + side * 9 * size, y: finger.point.y - 5 * size)
        let shoulder = CGPoint(x: pose.place.x - side * 12 * size, y: pose.place.y - 28 * size)
        let far = meadowGap(hold, shoulder)
        if isHolding, far > 50 * size {
            // Too quick for it: it lets go, and laughs.
            isHolding = false
            pats = 0
            laughLeft = 0.8
        }
        if far < 39 * size, finger.speed < 170 || isHolding {
            if !isHolding, doing == .sitting, reach[hand] > 0.8 {
                pat(seconds, tap)
                hold.y -= abs(sin(patting * .pi)) * 11 * size
            }
            wish.hands[hand] = hold
        } else if !isHolding {
            patting = 0
            pats = 0
        }
        wish.start = isHolding ? 12 : 30
    }

    /// Four pats, and it holds on.
    private mutating func pat(_ seconds: Double, _ tap: (Tap) -> Void) {
        let before = patting
        patting += seconds / 0.34
        guard Int(patting) > Int(before) else { return }
        pats += 1
        tap(.soft(0.7))
        guard pats >= 4 else { return }
        isHolding = true
        laughLeft = 1.3
        tap(.medium(0.5))
    }

    // MARK: By itself

    private mutating func live(_ seconds: Double, _ critters: [PlainsCritter], _ size: Double, _ wish: inout Wish) {
        if let called {
            answer(called, seconds, size, &wish)
        } else if let busy = critters.first(where: { $0.kind == .hedgehog && $0.shown > 0.4 }) {
            // The hedgehog it only watches: that one is busy.
            whim = .none
            wish.focus = CGPoint(x: busy.ground.x, y: busy.ground.y - 14)
        } else if let near = critters.filter({ $0.shown > 0.6 })
            .min(by: { meadowGap($0.ground, pose.place) < meadowGap($1.ground, pose.place) }) {
            endWhim()
            visit(near, size, &wish)
        } else {
            play(seconds, size, &wish)
        }
    }

    private mutating func answer(_ call: Call, _ seconds: Double, _ size: Double, _ wish: inout Wish) {
        let side = pose.place.x < call.point.x ? -1.0 : 1
        wish.goal = CGPoint(x: call.point.x + side * 40 * size, y: call.point.y + 8 * size)
        wish.focus = call.point
        called = call.left > seconds ? Call(point: call.point, left: call.left - seconds) : nil
        if doing == .sitting, rise.value > 0.8, call.left < 5.4 {
            // There, or as near as it can be: it pats the grass he stroked.
            called = nil
            whim = .patting
            whimTime = 0
        }
    }

    /// Close enough to point at it, never to take it.
    private func visit(_ near: PlainsCritter, _ size: Double, _ wish: inout Wish) {
        let from = pose.place.x - near.ground.x < 0 ? -1.0 : 1
        let goal = CGPoint(x: near.ground.x + from * 92 * size, y: near.ground.y + 10)
        wish.focus = CGPoint(x: near.ground.x, y: near.ground.y - near.height)
        if isCalm { return }
        if doing == .sitting, rise.value > 0.6, meadowGap(goal, pose.place) < 60 || near.height > 30 {
            wish.hands[from < 0 ? 1 : 0] = wish.focus
        }
        wish.goal = near.height > 140 ? nil : goal
    }

    private mutating func play(_ seconds: Double, _ size: Double, _ wish: inout Wish) {
        whimTime += seconds
        switch whim {
        case .none:
            wish.focus.y -= 4
            if whimTime > 1.5 {
                whimTime = 0
                whim = [isCalm ? .gazing : .patting, .laughing, .gazing][Int(time * 7.3) % 3]
            }
        case .patting:
            wish.focus = CGPoint(x: pose.place.x + sin(whimTime * 2) * 20, y: pose.place.y + 10)
            if whimTime > 2.1 { endWhim() }
            for index in 0..<2 {
                let side = index == 0 ? -1.0 : 1, beat = whimTime * 8 + Double(index) * .pi
                wish.hands[index] = CGPoint(
                    x: pose.place.x + side * 27 * size, y: pose.place.y - (5 + 10 * max(0, sin(beat))) * size
                )
            }
        case .laughing:
            laughLeft = max(laughLeft, 0.2)
            if whimTime > 1.2 { endWhim() }
        case .gazing:
            wish.focus = CGPoint(x: pose.place.x + 70, y: pose.place.y - 190)
            if whimTime > 1.8 { endWhim() }
        }
    }

    private mutating func endWhim() {
        whim = .none
        whimTime = 0
    }
}

import CoreGraphics
import Foundation
import HeroArt
import Observation

/// The night in the Swamp with no words, no steps and no end: his finger carries the two of them, even swaying brings the
/// sleep, and then the night itself is the toy. Safe as ADR-0133 has it: whatever the finger does, the sway has a top
/// speed and width, and the baby's head is always held; the cot is flat and holds only the baby, on its back.
@MainActor @Observable
final class Night: Toy {
    /// What is drawn, the one thing the picture reads: `scene` as it was at the end of the last tick.
    private(set) var shown = SwampLullaby()
    @ObservationIgnored private(set) var scene = SwampLullaby()
    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    @ObservationIgnored var isCalm = false
    @ObservationIgnored let tilt = Tilt()
    @ObservationIgnored var visible = CGRect(x: 0, y: 0, width: 390, height: 567)

    private enum Grip { case open, swaying, carrying, stroking }
    private struct Finger {
        let start: CGPoint
        var point: CGPoint
        /// Where it has been lately: a pull down or up is away from here.
        var slow: CGPoint
        var grip = Grip.open
        var held = 0.0
        var isOnBaby = false
        /// The sway as he took hold, and where the finger was.
        var sway = 0.0, anchor = CGPoint.zero
        /// Where he took the baby up or down, and how far it was on its way.
        var carriedFrom = 0.0
        /// Went down out of a sway: it takes a longer pull, so that a slanting sway never lays the baby down.
        var hasSwayed = false
        var lastRing: CGPoint
    }

    @ObservationIgnored private var finger: Finger?
    @ObservationIgnored private var fingerSpeed = 0.0
    @ObservationIgnored private var seen = CGPoint.zero
    @ObservationIgnored private var idle = 1.2
    @ObservationIgnored private var lastID = 0

    // The sway
    @ObservationIgnored private var speed = 0.0
    @ObservationIgnored private var lagSpeed = 0.0
    @ObservationIgnored private var dipSpeed = 0.0
    @ObservationIgnored private var farthest = 0.0
    @ObservationIgnored private var activity = 0.0

    // The baby
    @ObservationIgnored private var wish = 0.0
    @ObservationIgnored private var isWanted = false
    @ObservationIgnored private var isLeaving = false
    @ObservationIgnored private var inCot = 0.0
    @ObservationIgnored private var waking = 0.0
    @ObservationIgnored private var blink = (next: 2.0, time: 9.0)
    @ObservationIgnored private var dadBlink = (next: 3.0, time: 9.0)
    @ObservationIgnored private var yawn = 9.0
    @ObservationIgnored private var yawned = 0
    @ObservationIgnored private var giggle = 0.0
    /// What the two of them look at, and for how long.
    @ObservationIgnored private var sight: (point: CGPoint, left: Double)?

    // The night
    private struct Hop { let from, to: Int; var time = 0.0; let seconds: Double }
    private struct Frog { var pad: Int; var hop: Hop?; var next: CGPoint?; var squash = 0.0, squashSpeed = 0.0; var awake = 0.0; var peeks = 0.0; var sings = 9.0 }
    @ObservationIgnored private var frogs = [Frog(pad: 1), Frog(pad: 3), Frog(pad: 4)]
    @ObservationIgnored private var padSpeeds: [Double]
    @ObservationIgnored private var singer = 0
    @ObservationIgnored private var flies: [(home: CGPoint, speed: CGVector, lit: Double)]
    @ObservationIgnored private var heart = 0.0
    @ObservationIgnored private var sinceHeart = 99.0
    @ObservationIgnored private var sinceFalling = 99.0
    @ObservationIgnored private var moonTouched = 9.0
    @ObservationIgnored private var fishSpeed = CGVector(dx: -14, dy: 0)
    @ObservationIgnored private var fishGoal = CGPoint(x: 120, y: 520)

    init() {
        scene.pads = [
            .init(x: 44, y: 503, size: 0.8), .init(x: 104, y: 541, size: 1.08), .init(x: 190, y: 510, size: 0.82),
            .init(x: 268, y: 543, size: 1.1), .init(x: 346, y: 508, size: 0.9),
            // Only where the screen is tall.
            .init(x: 60, y: 606, size: 1.15), .init(x: 190, y: 598, size: 1.1), .init(x: 322, y: 612, size: 1.2)
        ]
        padSpeeds = scene.pads.map { _ in 0 }
        let pads = scene.pads
        scene.frogs = [(1, 1.02), (3, 1.1), (4, 0.8)].enumerated().map { index, frog in
            .init(x: pads[frog.0].x, y: pads[frog.0].y, size: frog.1, tone: index)
        }
        let homes = [
            (36, 236), (214, 196), (16, 296), (246, 246), (330, 206), (212, 120), (30, 150), (362, 160), (250, 300), (232, 64), (20, 372), (340, 316),
            (132, 486), (300, 494), (226, 530), (60, 560)
        ]
        flies = homes.map { (CGPoint(x: $0.0, y: $0.1), .zero, 0) }
        scene.flies = homes.map { .init(x: Double($0.0), y: Double($0.1)) }
    }

    // MARK: His finger

    private var isHolding: Bool { !scene.isInCot }
    private var isCarrying: Bool { finger?.grip == .carrying }
    private var dadX: Double { SwampLullaby.dadHome + (SwampLullaby.dadAtCot - SwampLullaby.dadHome) * scene.near }

    func touch(at point: CGPoint) {
        idle = 0
        guard var finger else { return land(at: point) }
        finger.point = point
        if finger.grip == .open { choose(&finger) }
        turn(&finger)
        if hypot(point.x - finger.lastRing.x, point.y - finger.lastRing.y) > 24, isWater(point) {
            finger.lastRing = point
            ring(point, 0.6)
            if finger.grip == .stroking { tap(.soft(0.22)) }
        }
        self.finger = finger
    }

    private func land(at point: CGPoint) {
        var finger = Finger(start: point, point: point, slow: point, lastRing: point)
        finger.anchor = point
        finger.sway = scene.sway
        finger.isOnBaby = isOnBaby(point)
        seen = point
        fingerSpeed = 0
        self.finger = finger
        sight = (point, 1.6)
        // Something at once, wherever it lands.
        speed += max(-0.5, min(0.5, (point.x - dadX) / 160)) * (isHolding ? 1 : 0.5)
        dipSpeed += 1.1
        if finger.isOnBaby {
            giggle = 1
            tap(.soft(0.6))
        } else if let frog = nearestFrog(to: point, within: 34) {
            poke(frog, from: point)
        } else if let fly = nearestFly(to: point, within: 30) {
            flies[fly].lit = max(flies[fly].lit, 1.25)
            tap(.light(0.55))
        } else if isWater(point) {
            ring(point, 1)
            tap(.soft(0.5))
            // An empty leaf calls the nearest frog.
            if let pad = scene.pads.firstIndex(where: { hypot(($0.x - point.x) / 34, ($0.y - point.y) / 15) < $0.size }) {
                padSpeeds[pad] += 60
                callFrog(to: pad)
            }
        } else if hypot(point.x - SwampLullaby.moon.x, point.y - SwampLullaby.moon.y) < 46 {
            moonTouched = 0
            tap(.soft(0.8))
        } else if point.y < 215, !isOnDad(point) {
            touchSky(point)
        } else {
            mark(&scene.glints, point, 1)
            tap(.soft(0.4))
        }
    }

    /// Along: they sway. Down or up: the baby goes with it. Over water and sky with the baby in its cot: the finger only plays.
    private func choose(_ finger: inout Finger) {
        let dx = finger.point.x - finger.start.x, dy = finger.point.y - finger.start.y
        guard hypot(dx, dy) > 8 else { return }
        if scene.isInCot, !isByTheCot(finger.start) {
            finger.grip = .stroking
        } else if abs(dy) > abs(dx) * 1.15 {
            take(&finger, at: finger.start)
        } else {
            finger.grip = .swaying
            finger.anchor = finger.point
            finger.sway = scene.sway
            sight = nil
        }
    }

    private func take(_ finger: inout Finger, at anchor: CGPoint) {
        finger.grip = .carrying
        finger.anchor = anchor
        finger.carriedFrom = scene.isInCot ? 1 : scene.carried
        isLeaving = false
    }

    /// From swaying he can go straight on, down to the cot, and back.
    private func turn(_ finger: inout Finger) {
        switch finger.grip {
        case .swaying:
            let down = finger.point.y - finger.slow.y, along = abs(finger.point.x - finger.slow.x)
            if abs(down) > 40, abs(down) > along * 2 {
                take(&finger, at: finger.slow)
                finger.hasSwayed = true
            }
        case .carrying:
            let along = abs(finger.point.x - finger.slow.x), down = abs(finger.point.y - finger.slow.y)
            if !scene.isInCot, scene.carried < 0.04, along > 22, along > down * 1.5 {
                finger.grip = .swaying
                finger.anchor = finger.point
                finger.sway = scene.sway
            }
        case .open, .stroking: break
        }
    }

    func lift() {
        guard let finger else { return }
        self.finger = nil
        idle = 0
        switch finger.grip {
        case .carrying:
            if scene.isInCot {
                // Pulled far enough, he takes it up by himself; else he lets it be.
                isWanted = finger.anchor.y - finger.point.y > 46
                isLeaving = !isWanted
                wish = 0
            } else {
                // Pulled past the rail it goes on down, as gently after a quick pull; before it, back to his chest.
                wish = isDrowsy && wish > (finger.carriedFrom > 0.5 ? 0.75 : finger.hasSwayed ? 0.5 : 0.25) ? 1 : 0
                isLeaving = wish == 1
            }
        case .open:
            if finger.isOnBaby, scene.isInCot { stir() }
        case .swaying, .stroking: break
        }
        farthest = 0
    }

    /// The system took the touch away: only what had already begun goes on.
    func lose() {
        guard finger != nil else { return }
        lift()
    }

    // MARK: Time

    func tick(_ seconds: Double) {
        let dt = min(seconds, 1 / 20)
        guard dt > 0 else { return }
        scene.time += dt
        idle += dt
        tilt.read(dt)
        if tilt.moving > 0.4 { idle = 0 }
        follow(dt)
        let steps = max(1, Int((dt * 240).rounded(.up)))
        for _ in 0..<steps { sway(dt / Double(steps)) }
        turns()
        carry(dt)
        sleep(dt)
        faces(dt)
        leaps(dt)
        glow(dt)
        swim(dt)
        fade(dt)
        call(dt)
        shown = scene
    }

    private func follow(_ dt: Double) {
        guard var finger else {
            fingerSpeed = toward(fingerSpeed, 0, 8, dt)
            return
        }
        finger.held += dt
        let moved = hypot(finger.point.x - seen.x, finger.point.y - seen.y) / dt
        seen = finger.point
        fingerSpeed = toward(fingerSpeed, moved, 9, dt)
        finger.slow.x = toward(finger.slow.x, finger.point.x, 2.2, dt)
        finger.slow.y = toward(finger.slow.y, finger.point.y, 2.2, dt)
        self.finger = finger
        // While he rocks they look at each other.
        if finger.grip == .stroking || finger.grip == .open { sight = (finger.point, 0.8) }
    }

    /// A weight on a spring. However fast the finger goes, its push and its speed have a limit: never a shake.
    private func sway(_ dt: Double) {
        var goal = 0.0, stiff = 5.0, soft = 0.95
        if var finger, finger.grip == .swaying {
            let wish = finger.sway + (finger.point.x - finger.anchor.x) / 88
            goal = max(-1, min(1, wish))
            // Past the end the hold slides along, so that turning back is felt at once.
            if wish != goal {
                finger.anchor.x = finger.point.x - (goal - finger.sway) * 88
                self.finger = finger
            }
            (stiff, soft) = (46, 11.5)
        } else if tilt.moving > 0.02 {
            goal = tilt.lean * tilt.moving
            stiff += 34 * tilt.moving
            soft += 9 * tilt.moving
        }
        if scene.near > 0.05 {
            goal *= 1 - scene.near
            stiff += 30 * scene.near
            soft += 9 * scene.near
        }
        speed += max(-13, min(13, (goal - scene.sway) * stiff - speed * soft)) * dt
        speed = max(-2.3, min(2.3, speed))
        scene.sway = max(-1.05, min(1.05, scene.sway + speed * dt))
        lagSpeed += max(-16, min(16, (scene.sway - scene.lag) * 34 - lagSpeed * 6)) * dt
        lagSpeed = max(-2.8, min(2.8, lagSpeed))
        scene.lag = max(-1.25, min(1.25, scene.lag + lagSpeed * dt))
        // At the knees: with each end of the sway a little, and as far as he is pulled while the baby isn't sleepy.
        var dip = abs(scene.sway) * 0.16
        if let finger, finger.grip == .carrying, !scene.isInCot, !isDrowsy {
            let down = max(0, finger.point.y - finger.anchor.y)
            dip += down / (down + 70) * 1.25
        }
        dipSpeed += max(-14, min(14, (dip - scene.dip) * 90 - dipSpeed * 12)) * dt
        scene.dip += dipSpeed * dt
    }

    /// Each end of a sway is felt, the frogs that are awake keep time with it, and the raft stirs the water.
    private func turns() {
        if abs(scene.sway) > abs(farthest), scene.sway * farthest >= 0 { farthest = scene.sway }
        guard abs(farthest) > 0.28, abs(farthest) - abs(scene.sway) > 0.07 || scene.sway * farthest < 0 else { return }
        let side = farthest > 0 ? 1.0 : -1
        if isHolding || finger != nil { tap(.soft(0.32 + 0.35 * abs(farthest) - 0.18 * scene.sleep)) }
        ring(CGPoint(x: 195 + side * 158, y: 490), 0.6)
        farthest = 0
        let awake = frogs.indices.filter { isFrogAwake($0) && frogs[$0].hop == nil }
        if !awake.isEmpty {
            singer += 1
            frogs[awake[singer % awake.count]].sings = 0
        }
    }

    // MARK: The baby: down, and up

    private var isDrowsy: Bool { scene.sleep > 0.66 }

    private func carry(_ dt: Double) {
        if let finger, finger.grip == .carrying {
            let down = finger.point.y - finger.anchor.y
            if scene.isInCot {
                isWanted = down < -10
            } else if finger.carriedFrom > 0.5 || isDrowsy || scene.carried > 0.02 {
                wish = max(0, min(1, finger.carriedFrom + down / 165))
            }
        }
        if scene.isInCot {
            inCot += dt
            let goes = isWanted || (isCarrying && !isLeaving)
            scene.near = approach(scene.near, goes ? 1 : scene.hands > 0.3 ? 1 : 0, dt, 1.7)
            scene.hands = approach(scene.hands, goes && scene.near > 0.55 ? 1 : 0, dt, 2.6)
            if isWanted, scene.hands > 0.995, scene.near > 0.995 {
                // In his hands: it comes up as far as he has pulled.
                scene.isInCot = false
                scene.carried = 1
                if var finger, finger.grip == .carrying {
                    finger.carriedFrom = 1
                    finger.anchor = CGPoint(x: finger.point.x, y: min(finger.anchor.y, finger.point.y + 120))
                    self.finger = finger
                } else {
                    wish = 0
                }
                isWanted = false
                tap(.soft(0.7))
            }
        } else {
            scene.hands = 1
            scene.carried = approach(scene.carried, wish, dt, 0.95)
            scene.near = approach(scene.near, min(1, scene.carried * 1.3), dt, 2.4)
            if scene.carried > 0.998, wish > 0.99 {
                if inCot == 0 { tap(.soft(0.75)) }
                inCot += dt
                // Down on the sheet: his hands wait for his finger.
                if finger == nil || inCot > 0.7 {
                    scene.isInCot = true
                    isLeaving = true
                    inCot = 0
                    waking = 0
                }
            } else {
                inCot = 0
            }
        }
        scene.steps += abs(scene.near - lastNear) * 5
        scene.stride = toward(scene.stride, min(1, abs(scene.near - lastNear) / dt * 1.4), 10, dt)
        lastNear = scene.near
    }

    @ObservationIgnored private var lastNear = 0.0

    /// Touched, or after a while: it opens its eyes by itself. Nothing is wrong.
    private func stir() {
        waking = 1
        yawn = 0
        tap(.soft(0.5))
    }

    private func sleep(_ dt: Double) {
        let abrupt = max(tilt.rough, min(1, max(0, (fingerSpeed - 950) / 700)) * (finger?.grip == .stroking ? 0 : 1))
        scene.alert = toward(scene.alert, abrupt > 0.15 ? 1 : 0, abrupt > 0.15 ? 9 : 0.55, dt)
        activity = toward(activity, abs(speed) + abs(dipSpeed) * 0.5, 1.1, dt)
        if waking > 0 {
            scene.sleep = toward(scene.sleep, 0.12, 1.1, dt)
            if scene.sleep < 0.2 { waking = 0 }
        } else if abrupt > 0.15 {
            scene.sleep = max(0, scene.sleep - dt * 0.3 * abrupt)
        } else if scene.alert < 0.45, !scene.isInCot || scene.sleep < 1 {
            // Even, gentle swaying: a quarter of a minute and it is asleep. Once nearly there it goes by itself.
            let rocked = min(1, activity / 0.55)
            let rate = scene.sleep > 0.9 || (scene.isInCot && scene.sleep > 0.6) ? max(0.4, rocked) : rocked
            scene.sleep = min(1, scene.sleep + dt / 16 * rate)
        }
        if scene.isInCot, scene.sleep >= 1, inCot > 48, !isCarrying { stir() }
        giggle = max(0, giggle - dt * 0.8)
        for (index, at) in [0.4, 0.7].enumerated() where scene.sleep > at && yawned == index {
            yawned = index + 1
            yawn = 0
        }
        if scene.sleep < 0.25 { yawned = 0 }
    }

    // MARK: Faces

    private func faces(_ dt: Double) {
        let sleep = scene.sleep
        blink.time += dt
        blink.next -= dt
        let long = 0.16 + 1.5 * sleep * sleep
        if blink.next < 0, sleep < 0.97 {
            blink = (long + 2.6 - 1.3 * sleep + Double.random(in: 0...1.4), 0)
        }
        // Down, shut for a moment, and up again: the sleepier, the slower.
        let part = blink.time / long
        let shut = part < 1 ? smooth(min(1, part / 0.35)) * (1 - smooth(max(0, (part - 0.55) / 0.45))) : 0
        let yawning = yawn < 1.9 ? smooth(min(1, yawn / 0.6)) * (1 - smooth(max(0, (yawn - 1.1) / 0.8))) : 0
        yawn += dt
        var open = 1 - 0.62 * smooth(max(0, (sleep - 0.15) / 0.75)) + 0.15 * scene.alert + 0.1 * giggle * (1 - sleep)
        open *= 1 - smooth(max(0, (sleep - 0.86) / 0.12))
        open = max(open, scene.alert * 0.9) * (1 - shut) * (1 - 0.8 * yawning)
        scene.eyes = toward(scene.eyes, open, 16, dt)
        scene.yawn = toward(scene.yawn, max(yawning, scene.alert * 0.22), 14, dt)
        scene.smile = toward(scene.smile, max(0.15, 0.55 - 0.35 * sleep + 0.5 * giggle - scene.alert * 0.4), 6, dt)
        let lively = max(giggle * (1 - 0.6 * sleep), max(scene.alert, smooth(1 - min(1, sleep * 1.5)) * (scene.isInCot ? 1 : 0.75)), yawning * 0.5)
        scene.kick = toward(scene.kick, lively, 3.5, dt)
        scene.wave += dt * (0.35 + 0.65 * scene.kick)
        scene.breath = sin(scene.time * (2.4 - 0.9 * sleep))

        dadBlink.time += dt
        dadBlink.next -= dt
        if dadBlink.next < 0 { dadBlink = (Double.random(in: 2.6...5), 0) }
        scene.dadEyes = 1 - 0.9 * max(0, 1 - abs(dadBlink.time - 0.09) / 0.09)

        // The baby's eyes go after what moves; his go to the baby, and for a moment to where he is touched.
        if sight != nil { sight?.left -= dt }
        if let left = sight?.left, left < 0 { sight = nil }
        let baby = scene.isInCot ? SwampLullaby.pillowless : CGPoint(x: dadX - 44, y: 324)
        let look = sight?.point
        let turn = look.map { max(-1, min(1, (baby.y - 40 - $0.y) / 130 + ($0.x - baby.x) / 400)) } ?? sin(scene.time * 0.55) * 0.5
        scene.gaze = toward(scene.gaze, turn * (1 - sleep), 5, dt)
        let head = CGPoint(x: dadX, y: 240), to = scene.alert > 0.3 || isCarrying ? baby : look ?? baby
        scene.dadLook.dx = toward(scene.dadLook.dx, max(-1, min(1, (to.x - head.x) / 90)), 5, dt)
        scene.dadLook.dy = toward(scene.dadLook.dy, max(-1, min(1, (to.y - head.y) / 120)), 5, dt)
    }

    // MARK: Frogs

    /// One by one they go quiet with the baby, the smallest last. A touch wakes one for a while.
    private func isFrogAwake(_ index: Int) -> Bool { frogs[index].awake > 0 || scene.sleep < [0.42, 0.62, 0.84][index] }

    private func padsInSight() -> [Int] { scene.pads.indices.filter { scene.pads[$0].y + 14 < visible.maxY } }

    /// Asleep, it opens one eye to see who it was, and shuts it again; touched once more, it is up.
    private func poke(_ index: Int, from point: CGPoint) {
        guard !isFrogAwake(index), frogs[index].hop == nil, frogs[index].peeks <= 0 else { return jump(index, from: point) }
        frogs[index].peeks = 1.7
        frogs[index].squashSpeed -= 3.5
        padSpeeds[frogs[index].pad] += 25
        tap(.soft(0.6))
    }

    private func jump(_ index: Int, from point: CGPoint) {
        frogs[index].awake = 7
        frogs[index].peeks = 0
        // In the air already: it goes on from where it lands.
        guard frogs[index].hop == nil else {
            frogs[index].next = point
            tap(.light(0.5))
            return
        }
        let taken = Set(frogs.map { $0.hop?.to ?? $0.pad }), at = scene.pads[frogs[index].pad]
        let free = padsInSight().filter { !taken.contains($0) }
        // Near ones more often, and not always the same.
        let cost = free.map { hypot(scene.pads[$0].x - at.x, (scene.pads[$0].y - at.y) * 2) + .random(in: 0...90) }
        let to = cost.min().flatMap { cost.firstIndex(of: $0) }.map { free[$0] }
        leap(index, to: to ?? frogs[index].pad)
    }

    private func callFrog(to pad: Int) {
        guard !frogs.contains(where: { ($0.hop?.to ?? $0.pad) == pad }) else { return }
        let calm = frogs.indices.filter { frogs[$0].hop == nil }, far = calm.map { abs(scene.pads[frogs[$0].pad].x - scene.pads[pad].x) }
        let near = far.min().flatMap { far.firstIndex(of: $0) }.map { calm[$0] }
        guard let near else { return }
        frogs[near].awake = 7
        leap(near, to: pad)
    }

    private func leap(_ index: Int, to pad: Int) {
        let from = scene.pads[frogs[index].pad], far = hypot(scene.pads[pad].x - from.x, scene.pads[pad].y - from.y)
        frogs[index].hop = Hop(from: frogs[index].pad, to: pad, seconds: 0.5 + far / 700)
        frogs[index].squashSpeed -= 5
        tap(.medium(0.55))
    }

    private func leaps(_ dt: Double) {
        for index in frogs.indices {
            var frog = frogs[index], drawn = scene.frogs[index]
            frog.awake = max(0, frog.awake - dt)
            frog.sings += dt
            frog.peeks = max(0, frog.peeks - dt)
            drawn.peek = toward(drawn.peek, frog.peeks > 0 ? 0.9 : 0, frog.peeks > 0 ? 14 : 5, dt)
            if var hop = frog.hop {
                hop.time += dt
                // A crouch first, short enough to be one with the touch.
                let part = min(1, max(0, (hop.time - 0.07) / hop.seconds))
                let from = scene.pads[hop.from], to = scene.pads[hop.to]
                drawn.x = from.x + (to.x - from.x) * part
                drawn.y = from.y + (to.y - from.y) * part
                drawn.height = 4 * part * (1 - part) * (44 + abs(to.x - from.x) * 0.16)
                drawn.lean = toward(drawn.lean, (to.x - from.x) / 9 * (1 - 2 * part), 14, dt)
                if hop.time - dt < 0.07, hop.time >= 0.07 {
                    padSpeeds[hop.from] += 70
                    ring(CGPoint(x: from.x, y: from.y + 3), 0.8)
                    frog.squashSpeed += 9
                }
                frog.hop = hop
                if part >= 1 {
                    frog.hop = nil
                    frog.pad = hop.to
                    frog.squashSpeed = -8
                    padSpeeds[hop.to] += 110
                    ring(CGPoint(x: to.x, y: to.y + 3), 1.25)
                    tap(.light(0.8))
                    sight = (CGPoint(x: to.x, y: to.y), 1)
                }
            } else {
                let pad = scene.pads[frog.pad]
                drawn.x = pad.x
                drawn.y = pad.y + pad.dip
                drawn.height = 0
                drawn.lean = toward(drawn.lean, pad.tilt * 0.6, 10, dt)
            }
            frog.squashSpeed += (-frog.squash * 260 - frog.squashSpeed * 15) * dt
            frog.squash = max(-0.6, min(0.6, frog.squash + frog.squashSpeed * dt))
            drawn.stretch = frog.squash
            // It swells and sinks, once for every sway.
            let song = frog.sings < 0.85 ? sin(.pi * frog.sings / 0.85) : 0
            drawn.throat = toward(drawn.throat, song * song, 18, dt)
            let blinks = (scene.time + Double(index) * 1.7).truncatingRemainder(dividingBy: 4.3) < 0.13
            drawn.eyes = toward(drawn.eyes, frog.hop != nil ? 1 : blinks ? 0 : isFrogAwake(index) ? 1 : 0, blinks ? 30 : isFrogAwake(index) ? 12 : 4, dt)
            let looks = sight?.point ?? (scene.isInCot ? SwampLullaby.pillowless : CGPoint(x: dadX, y: 320))
            let far = max(60, hypot(looks.x - drawn.x, looks.y - drawn.y))
            drawn.look.dx = toward(drawn.look.dx, (looks.x - drawn.x) / far, 7, dt)
            drawn.look.dy = toward(drawn.look.dy, (looks.y - drawn.y) / far, 7, dt)
            scene.frogs[index] = drawn
            if frog.hop == nil, let next = frog.next {
                frog.next = nil
                frogs[index] = frog
                jump(index, from: next)
            } else {
                frogs[index] = frog
            }
        }
        for index in scene.pads.indices {
            padSpeeds[index] += (-scene.pads[index].dip * 130 - padSpeeds[index] * 7) * dt
            scene.pads[index].dip = max(-5, min(9, scene.pads[index].dip + padSpeeds[index] * dt))
            scene.pads[index].tilt = sin(scene.time * 0.9 + Double(index) * 1.3) * 1.6 + scene.pads[index].dip * (index.isMultiple(of: 2) ? 0.5 : -0.5)
        }
    }

    // MARK: Light

    private func glow(_ dt: Double) {
        let hush = scene.sleep, playing = finger.map { isHolding ? $0.point.y < 300 && !isOnDad($0.point) : $0.grip == .stroking || $0.held > 0.2 } ?? false
        var lit = 0
        for index in flies.indices {
            var fly = flies[index], drawn = scene.flies[index]
            let shift = Double(index) * 1.9, slow = 1 - 0.6 * hush + 0.8 * scene.alert
            var to = CGPoint(x: fly.home.x + 24 * sin(scene.time * 0.31 + shift), y: fly.home.y + 15 * sin(scene.time * 0.43 + shift * 1.7))
            var pull = 1.1 * slow, drag = 1.6
            if let point = finger?.point, playing, hypot(point.x - drawn.x, point.y - drawn.y) < 120 {
                // They come after his finger, each at its own side of it, and light up.
                to = CGPoint(x: point.x + 24 * sin(shift * 2.1 + scene.time * 1.3), y: point.y - 12 + 20 * cos(shift * 2.1 + scene.time * 1.3))
                (pull, drag) = (26, 7)
                if fly.lit < 0.6, hypot(to.x - drawn.x, to.y - drawn.y) < 34 {
                    fly.lit = 1.15
                    tap(.light(0.35))
                }
            }
            if heart > 0 {
                let turn = Double(index) / Double(flies.count) * 2 * .pi
                let x = 16 * pow(sin(turn), 3), y = 13 * cos(turn) - 5 * cos(2 * turn) - 2 * cos(3 * turn) - cos(4 * turn)
                to = CGPoint(x: 196 + x * 2.7, y: 92 - y * 2.7)
                (pull, drag) = (9, 5)
                fly.lit = max(fly.lit, min(1, heart / 1.5) * 0.9)
            }
            fly.speed.dx += ((to.x - drawn.x) * pull - fly.speed.dx * drag) * dt
            fly.speed.dy += ((to.y - drawn.y) * pull - fly.speed.dy * drag) * dt
            let pace = hypot(fly.speed.dx, fly.speed.dy), top = 260.0
            if pace > top { fly.speed = CGVector(dx: fly.speed.dx / pace * top, dy: fly.speed.dy / pace * top) }
            drawn.x += fly.speed.dx * dt
            drawn.y += fly.speed.dy * dt
            fly.lit = max(0, fly.lit - dt * 0.11)
            if fly.lit > 0.35 { lit += 1 }
            let breath = 0.75 + 0.25 * sin(scene.time * (1.5 - 0.7 * hush) + shift)
            drawn.glow = toward(drawn.glow, ((0.62 - 0.36 * hush + 0.5 * scene.alert) * breath + fly.lit), 7, dt)
            flies[index] = fly
            scene.flies[index] = drawn
        }
        heart = max(0, heart - dt)
        sinceHeart += dt
        // Enough of them awake: for a moment they draw something for him.
        if lit >= 7, heart == 0, sinceHeart > 16 {
            heart = 6.5
            sinceHeart = 0
            tap(.medium(0.6))
        }
        moonTouched += dt
        scene.moonGlow = toward(scene.moonGlow, moonTouched < 1.2 ? 1 : 0, moonTouched < 1.2 ? 5 : 1.2, dt)
    }

    private func touchSky(_ point: CGPoint) {
        mark(&scene.stars, point, Double.random(in: 0.85...1.25))
        tap(.light(0.4))
        guard sinceFalling > 5, scene.falling == nil, scene.stars.count >= 3 else { return }
        sinceFalling = 0
        lastID += 1
        scene.falling = .init(id: lastID, x: min(visible.maxX - 20, point.x + 120), y: max(visible.minY + 20, point.y - 50))
        sight = (point, 2)
        tap(.soft(0.8))
    }

    // MARK: Water

    private func isWater(_ point: CGPoint) -> Bool { point.y > 482 || (point.y > 262 && point.y < 400 && !isOnDad(point) && !isByTheCot(point)) }

    private func ring(_ point: CGPoint, _ size: Double) {
        mark(&scene.rings, point, point.y < 400 ? size * 0.6 : size)
        if scene.rings.count > 14 { scene.rings.removeFirst() }
        for index in scene.pads.indices {
            let far = hypot(scene.pads[index].x - point.x, (scene.pads[index].y - point.y) * 2)
            if far < 90 { padSpeeds[index] += 22 * size * (1 - far / 90) }
        }
    }

    /// It goes its own way, and comes to a finger that rests on the water.
    private func swim(_ dt: Double) {
        var fish = scene.fish
        var top = 22.0
        if let finger, finger.point.y > 482, finger.held > 0.35 {
            fishGoal = CGPoint(x: finger.point.x, y: finger.point.y + 10)
            top = 120
            if hypot(fishGoal.x - fish.x, fishGoal.y - fish.y) < 26 { top = 14 }
        } else if hypot(fishGoal.x - fish.x, fishGoal.y - fish.y) < 24 {
            fishGoal = CGPoint(x: .random(in: 20...370), y: .random(in: 500...max(530, min(680, visible.maxY - 16))))
        }
        let dx = fishGoal.x - fish.x, dy = fishGoal.y - fish.y, far = max(1, hypot(dx, dy))
        fishSpeed.dx = toward(fishSpeed.dx, dx / far * top, 2.4, dt)
        fishSpeed.dy = toward(fishSpeed.dy, dy / far * top, 2.4, dt)
        fish.x += fishSpeed.dx * dt
        fish.y += fishSpeed.dy * dt
        var left = atan2(fishSpeed.dy, fishSpeed.dx) * 180 / .pi - fish.angle
        left -= (left / 360).rounded() * 360
        fish.angle += left * min(1, dt * 5)
        let pace = hypot(fishSpeed.dx, fishSpeed.dy)
        tail += dt * (3 + pace * 0.14)
        fish.tail = sin(tail) * 0.8
        fish.shown = toward(fish.shown, top > 22 || finger?.point.y ?? 0 > 482 ? 0.95 : 0.4, 2, dt)
        scene.fish = fish
    }

    @ObservationIgnored private var tail = 0.0

    private func fade(_ dt: Double) {
        for index in scene.rings.indices { scene.rings[index].age += dt / 1.9 }
        scene.rings.removeAll { $0.age >= 1 }
        for index in scene.glints.indices { scene.glints[index].age += dt / 0.8 }
        scene.glints.removeAll { $0.age >= 1 }
        for index in scene.stars.indices { scene.stars[index].age += dt / 3.2 }
        scene.stars.removeAll { $0.age >= 1 }
        sinceFalling += dt
        scene.falling?.age += dt / 1.8
        if let falling = scene.falling, falling.age >= 1 { scene.falling = nil }
    }

    private func mark(_ marks: inout [SwampLullaby.Mark], _ point: CGPoint, _ size: Double) {
        lastID += 1
        marks.append(.init(id: lastID, x: point.x, y: point.y, size: size))
    }

    // MARK: The quiet sign

    /// Left alone, a light shows the way: from side to side, down to the cot, up from it, or on the water.
    private func call(_ dt: Double) {
        guard idle > 3, finger == nil else {
            if let call = scene.call {
                let shown = call.shown - dt * 4
                scene.call = shown > 0 ? (call.point, shown) : nil
            }
            calling = 0
            return
        }
        calling += dt
        let turn = calling.truncatingRemainder(dividingBy: 4.2)
        func at(_ time: Double) -> CGPoint {
            let part = smooth(min(1, max(0, (time - 0.5) / 2.2)))
            if scene.isInCot {
                return scene.sleep < 0.6 ? CGPoint(x: 275 - 70 * part, y: 352 - 112 * part) : CGPoint(x: 232 + 16 * sin(time * 2.2), y: 512 + 5 * cos(time * 2.2))
            }
            if scene.sleep > 0.9 { return CGPoint(x: dadX + 20 + 130 * part, y: 340 + 52 * part * part) }
            let across = sin((time - 0.3) * 2.0)
            return CGPoint(x: dadX + 74 * across, y: 388 - 20 * across * across)
        }
        let shown = smooth(min(1, turn / 0.5)) * (1 - smooth(max(0, (turn - 3.3) / 0.8)))
        scene.call = (at(turn), shown)
        scene.callTail = (1...7).map { at(max(0, turn - Double($0) * 0.075)) }
        if scene.isInCot, scene.sleep >= 0.6, turn > 1, turn - dt <= 1 { ring(CGPoint(x: 232, y: 514), 0.9) }
    }

    @ObservationIgnored private var calling = 0.0

    // MARK: Places

    private func isOnBaby(_ point: CGPoint) -> Bool {
        if scene.isInCot { return point.x > 236 && point.x < 376 && point.y > 340 && point.y < 416 }
        guard scene.carried < 0.1 else { return false }
        return hypot(point.x - (dadX - 44 + scene.lag * 16), point.y - 320) < 36
    }

    private func isOnDad(_ point: CGPoint) -> Bool { abs(point.x - dadX - scene.sway * 14) < 62 && point.y > 160 && point.y < 450 }

    private func isByTheCot(_ point: CGPoint) -> Bool { (point.x > 180 && point.x < 388 && point.y > 318 && point.y < 455) || isOnDad(point) }

    private func nearestFrog(to point: CGPoint, within reach: Double) -> Int? {
        nearest(scene.frogs.map { hypot($0.x - point.x, $0.y - $0.height - 15 - point.y) }, within: reach)
    }

    private func nearestFly(to point: CGPoint, within reach: Double) -> Int? {
        nearest(scene.flies.map { hypot($0.x - point.x, $0.y - point.y) }, within: reach)
    }

    private func nearest(_ far: [Double], within reach: Double) -> Int? {
        guard let least = far.min(), least < reach else { return nil }
        return far.firstIndex(of: least)
    }

    // MARK: Motion

    /// Quick at first, then soft, the same at any frame rate.
    private func toward(_ value: Double, _ goal: Double, _ rate: Double, _ dt: Double) -> Double { goal + (value - goal) * exp(-rate * dt) }

    /// The same with a top speed, and all the way there.
    private func approach(_ value: Double, _ goal: Double, _ dt: Double, _ top: Double) -> Double {
        let left = goal - value
        guard abs(left) > 0.0015 else { return goal }
        let step = max(-top * dt, min(top * dt, left * min(1, dt * 7)))
        return value + (abs(step) < 0.06 * dt ? (left > 0 ? 1 : -1) * min(abs(left), 0.06 * dt) : step)
    }

    private func smooth(_ value: Double) -> Double {
        let part = min(1, max(0, value))
        return part * part * (3 - 2 * part)
    }
}

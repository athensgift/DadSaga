import CoreGraphics
import HeroArt

extension Night {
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
        var finger = Finger(at: point)
        finger.sway = scene.sway
        finger.isOnBaby = isOnBaby(point)
        seen = point
        fingerSpeed = 0
        self.finger = finger
        faces.sight = .init(point: point, left: 1.6)
        // Something at once, wherever it lands.
        rocking.speed += SwampEase.within(0.5, (point.x - dadX) / 160) * (isHolding ? 1 : 0.5)
        rocking.dipSpeed += 1.1
        if finger.isOnBaby {
            faces.giggle = 1
            tap(.soft(0.6))
        } else if let frog = nearestFrog(to: point, within: 34) {
            poke(frog, from: point)
        } else if let fly = nearestFly(to: point, within: 30) {
            flies[fly].lit = max(flies[fly].lit, 1.25)
            tap(.light(0.55))
        } else {
            touchPlace(point)
        }
    }

    private func touchPlace(_ point: CGPoint) {
        if isWater(point) {
            touchWater(point)
        } else if hypot(point.x - SwampLullaby.moon.x, point.y - SwampLullaby.moon.y) < 46 {
            sky.sinceMoon = 0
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
        let across = finger.point.x - finger.start.x, down = finger.point.y - finger.start.y
        guard hypot(across, down) > 8 else { return }
        if scene.isInCot, !isByTheCot(finger.start) {
            finger.grip = .stroking
        } else if abs(down) > abs(across) * 1.15 {
            take(&finger, at: finger.start)
        } else {
            finger.grip = .swaying
            finger.anchor = finger.point
            finger.sway = scene.sway
            faces.sight = nil
        }
    }

    private func take(_ finger: inout Finger, at anchor: CGPoint) {
        finger.grip = .carrying
        finger.anchor = anchor
        finger.carriedFrom = scene.isInCot ? 1 : scene.carried
        bedtime.isLeaving = false
    }

    /// From swaying he can go straight on, down to the cot, and back.
    private func turn(_ finger: inout Finger) {
        let down = abs(finger.point.y - finger.slow.y), along = abs(finger.point.x - finger.slow.x)
        switch finger.grip {
        case .swaying:
            guard down > 40, down > along * 2 else { return }
            take(&finger, at: finger.slow)
            finger.hasSwayed = true
        case .carrying:
            guard !scene.isInCot, scene.carried < 0.04, along > 22, along > down * 1.5 else { return }
            finger.grip = .swaying
            finger.anchor = finger.point
            finger.sway = scene.sway
        case .open, .stroking: break
        }
    }

    func lift() {
        guard let finger else { return }
        self.finger = nil
        idle = 0
        switch finger.grip {
        case .carrying: letGo(finger)
        case .open: if finger.isOnBaby, scene.isInCot { stir() }
        case .swaying, .stroking: break
        }
        rocking.farthest = 0
    }

    /// The system took the touch away: what he held goes back to where it was safe, his chest or the cot.
    func lose() {
        guard let finger else { return }
        self.finger = nil
        idle = 0
        rocking.farthest = 0
        guard finger.grip == .carrying else { return }
        bedtime.wish = 0
        bedtime.isWanted = false
        bedtime.isLeaving = scene.isInCot
    }

    func follow(_ step: Double) {
        guard var finger else {
            fingerSpeed = SwampEase.toward(fingerSpeed, 0, 8, step)
            return
        }
        finger.held += step
        let moved = hypot(finger.point.x - seen.x, finger.point.y - seen.y) / step
        seen = finger.point
        fingerSpeed = SwampEase.toward(fingerSpeed, moved, 9, step)
        finger.slow.x = SwampEase.toward(finger.slow.x, finger.point.x, 2.2, step)
        finger.slow.y = SwampEase.toward(finger.slow.y, finger.point.y, 2.2, step)
        self.finger = finger
        // While he rocks they look at each other.
        if finger.grip == .stroking || finger.grip == .open { faces.sight = .init(point: finger.point, left: 0.8) }
    }
}

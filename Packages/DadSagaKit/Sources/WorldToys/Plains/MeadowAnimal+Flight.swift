import CoreGraphics
import Foundation
import HeroArt

/// Those that fly and leap: round the child and over the grass, never at its face.
extension MeadowAnimal {
    // MARK: Butterfly

    /// Up from under his hand and round about; a finger that rests is a place to land.
    mutating func butterfly(_ seconds: Double, _ around: MeadowAround, _ chance: inout MeadowChance) {
        let perch = perch(around)
        critter.shown = isLeaving ? critter.shown : min(1, critter.shown + seconds * 3)
        if isPerched, perch == nil {
            isPerched = false
            goalTime = 0
            velocity.dy = 70
        }
        goalTime -= seconds
        if let perch {
            goal = CGPoint(x: perch.x, y: 24)
            critter.ground.y += (perch.y - critter.ground.y) * (1 - exp(-seconds * 2.5))
        } else if goalTime <= 0 {
            goalTime = 1 + chance.next() * 0.9
            let size = around.turf.size, isOver = time > 15
            goal = CGPoint(x: size.width * (0.12 + 0.76 * chance.next()), y: isOver ? size.height + 80 : 46 + chance.next() * 110)
        }
        let way = CGVector(dx: goal.x - critter.ground.x, dy: goal.y - critter.height), far = hypot(way.dx, way.dy)
        if perch != nil, !isPerched, far < 9 {
            isPerched = true
            around.tap(.soft(0.6))
        }
        if isPerched { rest(seconds, way) } else { flutter(seconds, way, far) }
        critter.tilt = tilt.value
        keepOff(around.kid, around.turf)
        if critter.ground.y - critter.height < -40 {
            isLeaving = true
            critter.shown = 0
        }
    }

    /// His finger, resting well away from the child.
    private func perch(_ around: MeadowAround) -> CGPoint? {
        let kid = around.kid, size = kid.scale(around.turf)
        guard let finger = around.finger, finger.held > 0.7, !kid.isHolding,
              meadowGap(finger.point, CGPoint(x: kid.pose.place.x, y: kid.pose.place.y - 36 * size)) > 92 * size
        else { return nil }
        return finger.point
    }

    private mutating func rest(_ seconds: Double, _ way: CGVector) {
        let ease = 1 - exp(-seconds * 14)
        critter.ground.x += way.dx * ease
        critter.height += way.dy * ease
        velocity = .zero
        critter.phase += seconds * 0.55
        critter.open = 0.55 + 0.45 * sin(critter.phase * 2 * .pi)
        tilt.pull(to: 0.25, tight: 8, firm: 0.8, seconds)
    }

    private mutating func flutter(_ seconds: Double, _ way: CGVector, _ far: Double) {
        let pace = min(125, far * 2.2 + 18)
        let ease = 1 - exp(-seconds * 3.2)
        velocity.dx += (way.dx / max(1, far) * pace - velocity.dx) * ease
        velocity.dy += (way.dy / max(1, far) * pace - velocity.dy) * ease
        critter.ground.x += velocity.dx * seconds
        critter.height += (velocity.dy + cos(critter.phase * 2 * .pi) * 42) * seconds
        critter.height = max(8, critter.height)
        critter.phase += seconds * 4.2
        critter.open = 0.5 + 0.5 * sin(critter.phase * 2 * .pi)
        tilt.pull(to: velocity.dx / 170, tight: 7, firm: 0.8, seconds)
    }

    /// Round the child, never at its face or within its hands' reach.
    mutating func keepOff(_ kid: MeadowKid, _ turf: PlainsTurf) {
        let size = kid.scale(turf), reach = 68 * size
        let middle = CGPoint(
            x: kid.pose.place.x + 13 * kid.pose.turn * (1 - kid.pose.sitting) * size, y: kid.pose.place.y - 36 * size
        )
        let away = CGVector(dx: critter.ground.x - middle.x, dy: critter.ground.y - critter.height - middle.y)
        let far = max(1, hypot(away.dx, away.dy))
        // Always over the grass, once it is up.
        let lowest = min(28, time * 45)
        if far >= reach { return critter.height = max(lowest, critter.height) }
        critter.ground.x = middle.x + away.dx / far * reach
        critter.height = critter.ground.y - middle.y - away.dy / far * reach
        if critter.height < lowest {
            critter.height = lowest
            let down = critter.ground.y - lowest - middle.y
            critter.ground.x = middle.x + (away.dx < 0 ? -1 : 1) * max(0, reach * reach - down * down).squareRoot()
        }
        // It slides along, over the top rather than through the grass.
        let inwards = velocity.dx * away.dx / far - velocity.dy * away.dy / far
        if inwards < 0 {
            velocity.dx -= inwards * away.dx / far
            velocity.dy += inwards * away.dy / far
        }
        velocity.dy += 3
    }

    // MARK: Grasshopper

    /// Three or four leaps, each with a swing of the grass.
    mutating func grasshopper(
        _ seconds: Double, _ isCrowded: Bool, _ around: MeadowAround, _ chance: inout MeadowChance
    ) {
        critter.shown = isLeaving ? critter.shown - seconds * 2 : min(1, critter.shown + seconds * 3.5)
        if let leap {
            fly(leap, seconds, around.turf)
            return
        }
        goalTime += seconds
        open.pull(to: 0, tight: 18, firm: 0.55, seconds)
        tilt.pull(to: 0, tight: 14, firm: 0.5, seconds)
        critter.open = max(0, open.value)
        critter.tilt = tilt.value
        let isTouched = isCrowded || around.finger.map { meadowGap($0.point, critter.ground) < 46 } ?? false
        guard !isLeaving, goalTime > (isTouched ? 0.35 : 1.15) else { return }
        if leaps >= 4 {
            isLeaving = true
            return
        }
        leaps += 1
        goalTime = 0
        leap = nextLeap(around, &chance)
        if leap != nil { around.turf.ripple(at: critter.ground, strength: 0.6) }
    }

    /// Over and past the child, never onto it nor over its face: if there is no such way now, it waits.
    private mutating func nextLeap(_ around: MeadowAround, _ chance: inout MeadowChance) -> Leap? {
        let turf = around.turf, size = turf.size, child = around.kid.pose.place, scale = turf.scale(at: critter.ground.y)
        let way = (95 + chance.next() * 35) * scale, ahead = critter.ground.x + critter.side * way
        if ahead > size.width + 20 || ahead < -20, leaps < 3 { critter.side *= -1 }
        var landing = CGPoint(x: critter.ground.x + critter.side * way, y: critter.ground.y + (chance.next() - 0.5) * 50)
        landing.y = min(size.height - 26, max(PlainsTurf.top(in: size) + 30, landing.y))
        if meadowGap(landing, child) < 125 * scale { landing.y = child.y + (landing.y < child.y ? -1 : 1) * 128 * scale }
        // Where the child will be by then, if it is on its way.
        let kid = around.kid, keep = (PlainsCrawler.reach + 20) * kid.scale(turf)
        let meeting = CGPoint(x: landing.x - kid.velocity.dx * 0.6, y: landing.y - kid.velocity.dy * 0.6)
        guard Self.nearest(of: child, between: critter.ground, meeting) >= keep else { return nil }
        return Leap(from: critter.ground, landing: landing)
    }

    /// How near the way from `from` to `end` comes to `point`. Seen from the child, a leap while it crawls goes from where
    /// the grasshopper is to where it lands less the child's own way.
    static func nearest(of point: CGPoint, between from: CGPoint, _ end: CGPoint) -> Double {
        let way = CGVector(dx: end.x - from.x, dy: end.y - from.y), length = way.dx * way.dx + way.dy * way.dy
        let part = length < 0.01 ? 0 : min(1, max(0, ((point.x - from.x) * way.dx + (point.y - from.y) * way.dy) / length))
        return meadowGap(point, CGPoint(x: from.x + way.dx * part, y: from.y + way.dy * part))
    }

    private mutating func fly(_ leap: Leap, _ seconds: Double, _ turf: PlainsTurf) {
        let scale = turf.scale(at: critter.ground.y)
        var leap = leap
        leap.part += seconds / 0.6
        let part = min(1, leap.part)
        critter.ground = CGPoint(
            x: leap.from.x + (leap.landing.x - leap.from.x) * part, y: leap.from.y + (leap.landing.y - leap.from.y) * part
        )
        critter.height = 4 * part * (1 - part) * 78 * scale
        open.pull(to: part < 0.75 ? 1 : 0.3, tight: 24, firm: 0.8, seconds)
        tilt.pull(to: (part - 0.5) * 1.3, tight: 20, firm: 0.9, seconds)
        critter.open = max(0, open.value)
        critter.tilt = tilt.value
        self.leap = leap
        guard part >= 1 else { return }
        self.leap = nil
        goalTime = 0
        turf.ripple(at: leap.landing, strength: 0.5)
        if leap.landing.x < -15 || leap.landing.x > turf.size.width + 15 {
            isLeaving = true
            critter.shown = 0
        }
    }
}

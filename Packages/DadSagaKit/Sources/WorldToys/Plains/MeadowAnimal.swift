import CoreGraphics
import Foundation
import HeroArt

/// What the animals live among.
@MainActor
struct MeadowAround {
    let finger: Meadow.Touch?
    let kid: MeadowKid
    let turf: PlainsTurf
    let tap: (Tap) -> Void
}

/// One animal, from the moment it comes out until it has gone.
@MainActor
struct MeadowAnimal {
    struct Leap {
        let from, landing: CGPoint
        /// 0 to 1.
        var part = 0.0
    }

    var critter: PlainsCritter
    var time = 0.0
    var isLeaving = false
    /// The blade a ladybird climbs, and how far up it is, 0 to 1.
    var blade: Int?
    var climbed = 0.06
    var velocity = CGVector.zero
    var goal = CGPoint.zero
    var goalTime = 0.0
    var leap: Leap?
    var leaps = 0
    var shy = 0.0
    var isPerched = false
    var open = MeadowSpring(0), horns = MeadowSpring(0), tilt = MeadowSpring(0)

    init(critter: PlainsCritter) { self.critter = critter }

    mutating func move(from old: CGSize, in turf: PlainsTurf, child: CGPoint) {
        let size = turf.size, keep = (PlainsCrawler.reach + 20) * PlainsCrawler.size * turf.scale(at: child.y)
        var ground = PlainsTurf.moved(critter.ground, from: old, to: size)
        if critter.kind == .hedgehog {
            ground.y = Self.hedgehogRow(in: turf, child: child)
        } else if meadowGap(ground, child) < keep {
            // On the side with room.
            ground.x = child.x + (child.x - keep > 46 ? -keep : keep)
        }
        critter.ground = ground
        goal.x *= size.width / old.width
        // It lands where it is, and leaps on from there.
        leap = nil
        if critter.kind == .grasshopper { critter.height = 0 }
        if blade != nil { blade = turf.blade(near: ground) }
    }

    mutating func tick(
        _ seconds: Double, _ around: MeadowAround, _ chance: inout MeadowChance, _ pushes: inout [PlainsTurf.Push]
    ) {
        time += seconds
        // Whoever is on the ground makes room as the child comes.
        let child = around.kid.pose.place, isCrowded = meadowGap(critter.ground, child) < 118 * around.turf.scale(at: child.y)
        switch critter.kind {
        case .ladybird: ladybird(seconds, isCrowded, around)
        case .snail: snail(seconds, isCrowded, around.finger, around.kid, &pushes)
        case .butterfly: butterfly(seconds, around, &chance)
        case .grasshopper: grasshopper(seconds, isCrowded, around, &chance)
        case .hedgehog: hedgehog(seconds, around.turf, &pushes)
        }
    }

    // MARK: Ladybird

    /// Up a tall blade, a look round from the top, and off.
    private mutating func ladybird(_ seconds: Double, _ isCrowded: Bool, _ around: MeadowAround) {
        let turf = around.turf
        guard let blade else {
            flyOff(seconds)
            return keepOff(around.kid, turf)
        }
        critter.shown = min(1, critter.shown + seconds * 3)
        // It stops now and then, as they do.
        let pace = max(0, 0.6 + sin(time * 3.1)) * 0.27
        if climbed < 1 {
            climbed = min(1, climbed + seconds * pace)
            critter.phase += seconds * pace * 9
            goalTime = 0
        } else { goalTime += seconds }
        let (point, angle) = turf.place(on: blade, at: climbed), root = turf.root(of: blade)
        critter.ground = CGPoint(x: point.x, y: root.y + 5)
        critter.height = root.y + 5 - point.y
        tilt.pull(to: angle, tight: 20, firm: 0.8, seconds)
        critter.tilt = tilt.value
        let isShaken = isCrowded || (abs(angle) > 1.15 && time > 0.9)
        open.pull(to: goalTime > 0.9 || isShaken ? 1 : 0, tight: 13, firm: 0.7, seconds)
        critter.open = max(0, open.value)
        if open.value > 0.9 {
            self.blade = nil
            velocity = CGVector(dx: critter.side * 20, dy: 40)
            turf.ripple(at: root, strength: 0.25)
        }
    }

    private mutating func flyOff(_ seconds: Double) {
        velocity.dx += (critter.side * 70 + sin(time * 3) * 60 - velocity.dx) * seconds * 1.6
        velocity.dy += (95 - velocity.dy) * seconds * 1.8
        critter.ground.x += velocity.dx * seconds
        critter.height += velocity.dy * seconds
        critter.phase += seconds * 9
        tilt.pull(to: velocity.dx / 130, tight: 7, firm: 0.9, seconds)
        critter.tilt = tilt.value
        if critter.ground.y - critter.height < -20 {
            isLeaving = true
            critter.shown = 0
        }
    }

    // MARK: Snail

    /// Out of its shell when the hand is gentle, in again when it is not.
    private mutating func snail(
        _ seconds: Double, _ isCrowded: Bool, _ finger: Meadow.Touch?, _ kid: MeadowKid, _ pushes: inout [PlainsTurf.Push]
    ) {
        if let finger {
            let far = meadowGap(finger.point, critter.ground)
            if far < 30 || (far < 62 && finger.speed > 130) { shy = 1.3 }
        }
        shy -= seconds
        // The child stops before it; it waits in its shell until there is room.
        if isCrowded { shy = max(shy, 0.6) }
        let leaves = time > 17, isOut = time > 0.5 && shy <= 0 && !leaves
        open.pull(to: isOut ? 1 : 0, tight: isOut ? 4.5 : 12, firm: 0.85, seconds)
        horns.pull(to: isOut && open.value > 0.75 ? 1 : 0, tight: isOut ? 8 : 16, firm: 0.4, seconds)
        critter.open = min(1.05, max(0, open.value))
        critter.horns = max(0, horns.value)
        critter.phase += seconds * 0.55 * critter.open
        // On its way, but never towards the child once it is near.
        let child = kid.pose.place, isToIt = (child.x - critter.ground.x) * critter.side > 0
        if horns.value > 0.6, !(isCrowded && isToIt) { critter.ground.x += critter.side * 6 * seconds }
        isLeaving = leaves && open.value < 0.1
        critter.shown = isLeaving ? critter.shown - seconds * 1.2 : min(1, critter.shown + seconds * 2.4)
        pushes.append(.init(
            from: critter.ground, to: critter.ground, radius: 32, strength: 0.85 * max(0, critter.shown), shedsDew: false
        ))
    }

    // MARK: Hedgehog

    /// Across the far grass, or close to us: wherever the child isn't.
    static func hedgehogRow(in turf: PlainsTurf, child: CGPoint) -> Double {
        let size = turf.size, top = PlainsTurf.top(in: size)
        let isFar = child.y > top + (size.height - top) * 0.46
        return isFar ? max(top + 26, child.y - 190) : min(size.height - 22, child.y + 190)
    }

    /// Straight across with its leaf, and one glance on the way. Nobody stops it.
    private mutating func hedgehog(_ seconds: Double, _ turf: PlainsTurf, _ pushes: inout [PlainsTurf.Push]) {
        let pace = 72 * turf.scale(at: critter.ground.y) * critter.side, from = critter.ground
        critter.ground.x += pace * seconds
        critter.phase += abs(pace) * seconds / 30
        let isMidway = abs(critter.ground.x - turf.size.width / 2) < 46
        open.pull(to: isMidway ? 1 : 0, tight: 9, firm: 0.9, seconds)
        critter.open = max(0, open.value)
        pushes.append(.init(
            from: from, to: critter.ground, velocity: CGVector(dx: pace, dy: 0), radius: 48, strength: 0.9, shedsDew: true
        ))
        if critter.side > 0 ? critter.ground.x > turf.size.width + 60 : critter.ground.x < -60 {
            isLeaving = true
            critter.shown = 0
        }
    }
}

import CoreGraphics
import Foundation
import HeroArt

/// The animals his hand wakes. Each comes out of the grass, does its one thing and goes; none is caught, and none comes
/// within the child's reach.
@MainActor
struct MeadowLife {
    private struct Animal {
        var critter: PlainsCritter
        var time = 0.0
        var blade: Int?
        var part = 0.06
        var isLeaving = false
        var velocity = CGVector.zero
        var goal = CGPoint.zero
        var goalTime = 0.0
        var leap: (from: CGPoint, to: CGPoint, time: Double)?
        var leaps = 0
        var shy = 0.0
        var isPerched = false
        var open = MeadowSpring(0), horns = MeadowSpring(0), tilt = MeadowSpring(0)
    }

    private var animals: [Animal] = []
    private(set) var pushes: [PlainsTurf.Push] = []
    private var stroked = 0.0
    private var next = 130.0
    private var turnOf = 0
    private var lastID = 0
    private var dice = 0.37

    var critters: [PlainsCritter] { animals.map(\.critter) }

    private static let order: [PlainsCritter.Kind] = [
        .ladybird, .butterfly, .snail, .grasshopper, .hedgehog, .butterfly, .ladybird, .snail, .butterfly, .grasshopper
    ]

    mutating func clear() { animals = [] }
    mutating func stroke(_ units: Double) { stroked += units }

    private mutating func random() -> Double {
        dice = (dice * 997.13 + 0.618).truncatingRemainder(dividingBy: 1)
        return dice
    }

    mutating func tick(_ dt: Double, finger: Meadow.Touch?, kid: MeadowKid, turf: PlainsTurf, tap: (Tap) -> Void) {
        pushes = []
        if stroked > next, animals.count < 4, let finger { wake(finger, kid, turf, tap) }
        for index in animals.indices {
            var animal = animals[index]
            animal.time += dt
            // Whoever is on the ground makes room as the child comes.
            let room = 118 * turf.scale(at: kid.pose.place.y)
            let isCrowded = meadowGap(animal.critter.ground, kid.pose.place) < room
            switch animal.critter.kind {
            case .ladybird: ladybird(&animal, dt, isCrowded, turf)
            case .snail: snail(&animal, dt, finger, isCrowded, turf)
            case .butterfly: butterfly(&animal, dt, finger, kid, turf, tap)
            case .grasshopper: grasshopper(&animal, dt, finger, isCrowded, kid, turf)
            case .hedgehog: hedgehog(&animal, dt, finger, turf)
            }
            animals[index] = animal
        }
        animals.removeAll { $0.isLeaving && $0.critter.shown <= 0 }
    }

    // MARK: Coming out

    private mutating func wake(_ finger: Meadow.Touch, _ kid: MeadowKid, _ turf: PlainsTurf, _ tap: (Tap) -> Void) {
        let kind = Self.order[turnOf % Self.order.count]
        let size = turf.size, top = PlainsTurf.top(in: size), child = kid.pose.place
        let speed = max(1, finger.speed), back = 34.0, turn = random() < 0.5 ? -1.0 : 1
        var spot = CGPoint(
            x: finger.point.x - finger.velocity.dx / speed * back - finger.velocity.dy / speed * 26 * turn,
            y: finger.point.y - finger.velocity.dy / speed * back + finger.velocity.dx / speed * 26 * turn
        )
        // Well out of the child's reach.
        let keep = (kind == .snail ? 175.0 : 140) * turf.scale(at: child.y)
        if meadowGap(spot, child) < keep { spot.x = child.x + (child.x > size.width / 2 ? -keep : keep) }
        spot = CGPoint(x: min(size.width - 46, max(46, spot.x)), y: min(size.height - 30, max(top + 34, spot.y)))
        guard meadowGap(spot, child) > keep * 0.85 || kind == .hedgehog else { return }
        guard kind != .hedgehog || !animals.contains(where: { $0.critter.kind == .hedgehog }) else { return }
        turnOf += 1
        stroked = 0
        next = 300 + random() * 260
        lastID += 1
        var animal = Animal(critter: PlainsCritter(id: lastID, kind: kind, ground: spot))
        animal.critter.look = lastID
        animal.critter.side = (kind == .snail ? spot.x < size.width / 2 : spot.x > child.x) ? 1 : -1
        switch kind {
        case .ladybird: animal.blade = turf.blade(near: spot)
        case .hedgehog:
            // Across the far grass, or close to us: wherever the child isn't.
            let isFar = child.y > top + (size.height - top) * 0.46
            animal.critter.side = random() < 0.5 ? -1 : 1
            animal.critter.ground = CGPoint(
                x: animal.critter.side > 0 ? -50 : size.width + 50, y: isFar ? max(top + 26, child.y - 190) : min(size.height - 22, child.y + 190)
            )
            animal.critter.shown = 1
        default: break
        }
        animals.append(animal)
        tap(.light(0.6))
    }

    // MARK: One by one

    /// Up a tall blade, a look round from the top, and off.
    private mutating func ladybird(_ animal: inout Animal, _ dt: Double, _ isCrowded: Bool, _ turf: PlainsTurf) {
        guard let blade = animal.blade else {
            // In the air.
            animal.velocity.dx += (animal.critter.side * 70 + sin(animal.time * 3) * 60 - animal.velocity.dx) * dt * 1.6
            animal.velocity.dy += (95 - animal.velocity.dy) * dt * 1.8
            animal.critter.ground.x += animal.velocity.dx * dt
            animal.critter.height += animal.velocity.dy * dt
            animal.critter.phase += dt * 9
            animal.tilt.pull(to: animal.velocity.dx / 130, tight: 7, firm: 0.9, dt)
            animal.critter.tilt = animal.tilt.at
            if animal.critter.ground.y - animal.critter.height < -20 {
                animal.isLeaving = true
                animal.critter.shown = 0
            }
            return
        }
        animal.critter.shown = min(1, animal.critter.shown + dt * 3)
        // It stops now and then, as they do.
        let pace = max(0, 0.6 + sin(animal.time * 3.1)) * 0.27
        let isUp = animal.part >= 1
        if !isUp {
            animal.part = min(1, animal.part + dt * pace)
            animal.critter.phase += dt * pace * 9
            animal.goalTime = 0
        } else { animal.goalTime += dt }
        let (point, angle) = turf.place(on: blade, at: animal.part), root = turf.root(of: blade)
        animal.critter.ground = CGPoint(x: point.x, y: root.y + 5)
        animal.critter.height = root.y + 5 - point.y
        animal.tilt.pull(to: angle, tight: 20, firm: 0.8, dt)
        animal.critter.tilt = animal.tilt.at
        let isShaken = isCrowded || (abs(angle) > 1.15 && animal.time > 0.9)
        animal.open.pull(to: animal.goalTime > 0.9 || isShaken ? 1 : 0, tight: 13, firm: 0.7, dt)
        animal.critter.open = max(0, animal.open.at)
        if animal.open.at > 0.9 {
            animal.blade = nil
            animal.velocity = CGVector(dx: animal.critter.side * 20, dy: 40)
            turf.ripple(at: root, strength: 0.25)
        }
    }

    /// Out of its shell when the hand is gentle, in again when it is not.
    private mutating func snail(_ animal: inout Animal, _ dt: Double, _ finger: Meadow.Touch?, _ isCrowded: Bool, _ turf: PlainsTurf) {
        if let finger {
            let far = meadowGap(finger.point, animal.critter.ground)
            if far < 30 || (far < 62 && finger.speed > 130) { animal.shy = 1.3 }
        }
        animal.shy -= dt
        // The child stops before it; it waits in its shell until there is room.
        if isCrowded { animal.shy = max(animal.shy, 0.6) }
        let leaves = animal.time > 17, isOut = animal.time > 0.5 && animal.shy <= 0 && !leaves
        animal.open.pull(to: isOut ? 1 : 0, tight: isOut ? 4.5 : 12, firm: 0.85, dt)
        animal.horns.pull(to: isOut && animal.open.at > 0.75 ? 1 : 0, tight: isOut ? 8 : 16, firm: 0.4, dt)
        animal.critter.open = min(1.05, max(0, animal.open.at))
        animal.critter.horns = max(0, animal.horns.at)
        animal.critter.phase += dt * 0.55 * animal.critter.open
        if animal.horns.at > 0.6 { animal.critter.ground.x += animal.critter.side * 6 * dt }
        animal.isLeaving = leaves && animal.open.at < 0.1
        animal.critter.shown = animal.isLeaving ? animal.critter.shown - dt * 1.2 : min(1, animal.critter.shown + dt * 2.4)
        pushes.append(.init(from: animal.critter.ground, to: animal.critter.ground, radius: 32, strength: 0.85 * max(0, animal.critter.shown), shedsDew: false))
    }

    /// Up from under his hand and round about; a finger that rests is a place to land.
    private mutating func butterfly(
        _ animal: inout Animal, _ dt: Double, _ finger: Meadow.Touch?, _ kid: MeadowKid, _ turf: PlainsTurf, _ tap: (Tap) -> Void
    ) {
        let size = turf.size
        animal.critter.shown = animal.isLeaving ? animal.critter.shown : min(1, animal.critter.shown + dt * 3)
        let isStill = finger.map { $0.held > 0.7 && meadowGap($0.point, CGPoint(x: kid.pose.place.x, y: kid.pose.place.y - 36 * kid.scale(turf))) > 92 * kid.scale(turf) } ?? false
        if animal.isPerched, !isStill || kid.isHolding {
            animal.isPerched = false
            animal.goalTime = 0
            animal.velocity.dy = 70
        }
        animal.goalTime -= dt
        if isStill, !kid.isHolding, let finger {
            animal.goal = CGPoint(x: finger.point.x, y: 24)
            animal.critter.ground.y += (finger.point.y - animal.critter.ground.y) * (1 - exp(-dt * 2.5))
        } else if animal.goalTime <= 0 {
            animal.goalTime = 1 + random() * 0.9
            let isOver = animal.time > 15
            animal.goal = CGPoint(x: size.width * (0.12 + 0.76 * random()), y: isOver ? size.height + 80 : 46 + random() * 110)
        }
        let dx = animal.goal.x - animal.critter.ground.x, dy = animal.goal.y - animal.critter.height, far = hypot(dx, dy)
        if isStill, !animal.isPerched, far < 9 {
            animal.isPerched = true
            tap(.soft(0.6))
        }
        if animal.isPerched {
            let ease = 1 - exp(-dt * 14)
            animal.critter.ground.x += dx * ease
            animal.critter.height += dy * ease
            animal.velocity = .zero
            animal.critter.phase += dt * 0.55
            animal.critter.open = 0.55 + 0.45 * sin(animal.critter.phase * 2 * .pi)
            animal.tilt.pull(to: 0.25, tight: 8, firm: 0.8, dt)
        } else {
            let pace = min(125, far * 2.2 + 18)
            let ease = 1 - exp(-dt * 3.2)
            animal.velocity.dx += (dx / max(1, far) * pace - animal.velocity.dx) * ease
            animal.velocity.dy += (dy / max(1, far) * pace - animal.velocity.dy) * ease
            animal.critter.ground.x += animal.velocity.dx * dt
            animal.critter.height += (animal.velocity.dy + cos(animal.critter.phase * 2 * .pi) * 42) * dt
            animal.critter.height = max(8, animal.critter.height)
            animal.critter.phase += dt * 4.2
            animal.critter.open = 0.5 + 0.5 * sin(animal.critter.phase * 2 * .pi)
            animal.tilt.pull(to: animal.velocity.dx / 170, tight: 7, firm: 0.8, dt)
        }
        animal.critter.tilt = animal.tilt.at
        keepOff(&animal, kid, turf)
        if animal.critter.ground.y - animal.critter.height < -40 {
            animal.isLeaving = true
            animal.critter.shown = 0
        }
    }

    /// Round the child, never at its face or within its hands' reach.
    private func keepOff(_ animal: inout Animal, _ kid: MeadowKid, _ turf: PlainsTurf) {
        let size = kid.scale(turf), reach = 68 * size
        let middle = CGPoint(x: kid.pose.place.x + 13 * kid.pose.turn * (1 - kid.pose.up) * size, y: kid.pose.place.y - 36 * size)
        let dx = animal.critter.ground.x - middle.x, dy = animal.critter.ground.y - animal.critter.height - middle.y
        let far = max(1, hypot(dx, dy))
        // Always over the grass, once it is up.
        let lowest = min(28, animal.time * 45)
        if far >= reach { return animal.critter.height = max(lowest, animal.critter.height) }
        animal.critter.ground.x = middle.x + dx / far * reach
        animal.critter.height = animal.critter.ground.y - middle.y - dy / far * reach
        if animal.critter.height < lowest {
            animal.critter.height = lowest
            let down = animal.critter.ground.y - lowest - middle.y
            animal.critter.ground.x = middle.x + (dx < 0 ? -1 : 1) * max(0, reach * reach - down * down).squareRoot()
        }
        // It slides along, over the top rather than through the grass.
        let inwards = animal.velocity.dx * dx / far - animal.velocity.dy * dy / far
        if inwards < 0 {
            animal.velocity.dx -= inwards * dx / far
            animal.velocity.dy += inwards * dy / far
        }
        animal.velocity.dy += 3
    }

    /// Three or four leaps, each with a swing of the grass.
    private mutating func grasshopper(_ animal: inout Animal, _ dt: Double, _ finger: Meadow.Touch?, _ isCrowded: Bool, _ kid: MeadowKid, _ turf: PlainsTurf) {
        let size = turf.size, scale = turf.scale(at: animal.critter.ground.y)
        animal.critter.shown = animal.isLeaving ? animal.critter.shown - dt * 2 : min(1, animal.critter.shown + dt * 3.5)
        guard var leap = animal.leap else {
            animal.goalTime += dt
            animal.open.pull(to: 0, tight: 18, firm: 0.55, dt)
            animal.tilt.pull(to: 0, tight: 14, firm: 0.5, dt)
            animal.critter.open = max(0, animal.open.at)
            animal.critter.tilt = animal.tilt.at
            let isTouched = isCrowded || finger.map { meadowGap($0.point, animal.critter.ground) < 46 } ?? false
            guard !animal.isLeaving, animal.goalTime > (isTouched ? 0.35 : 1.15) else { return }
            if animal.leaps >= 4 {
                animal.isLeaving = true
                return
            }
            animal.leaps += 1
            let way = (95 + random() * 35) * scale
            if animal.critter.ground.x + animal.critter.side * way > size.width + 20 || animal.critter.ground.x + animal.critter.side * way < -20 {
                if animal.leaps < 3 { animal.critter.side *= -1 }
            }
            var to = CGPoint(x: animal.critter.ground.x + animal.critter.side * way, y: animal.critter.ground.y + (random() - 0.5) * 50)
            to.y = min(size.height - 26, max(PlainsTurf.top(in: size) + 30, to.y))
            // Over and past the child, never onto it.
            if meadowGap(to, kid.pose.place) < 125 * scale { to.y = kid.pose.place.y + (to.y < kid.pose.place.y ? -1 : 1) * 128 * scale }
            animal.leap = (animal.critter.ground, to, 0)
            turf.ripple(at: animal.critter.ground, strength: 0.6)
            return
        }
        leap.time += dt / 0.6
        let part = min(1, leap.time)
        animal.critter.ground = CGPoint(x: leap.from.x + (leap.to.x - leap.from.x) * part, y: leap.from.y + (leap.to.y - leap.from.y) * part)
        animal.critter.height = 4 * part * (1 - part) * 78 * scale
        animal.open.pull(to: part < 0.75 ? 1 : 0.3, tight: 24, firm: 0.8, dt)
        animal.tilt.pull(to: (part - 0.5) * 1.3, tight: 20, firm: 0.9, dt)
        animal.critter.open = max(0, animal.open.at)
        animal.critter.tilt = animal.tilt.at
        animal.leap = leap
        if part >= 1 {
            animal.leap = nil
            animal.goalTime = 0
            turf.ripple(at: leap.to, strength: 0.5)
            if leap.to.x < -15 || leap.to.x > size.width + 15 {
                animal.isLeaving = true
                animal.critter.shown = 0
            }
        }
    }

    /// Straight across with its leaf, and one glance on the way. Nobody stops it.
    private mutating func hedgehog(_ animal: inout Animal, _ dt: Double, _ finger: Meadow.Touch?, _ turf: PlainsTurf) {
        let pace = 72 * turf.scale(at: animal.critter.ground.y) * animal.critter.side, from = animal.critter.ground
        animal.critter.ground.x += pace * dt
        animal.critter.phase += abs(pace) * dt / 30
        let middle = abs(animal.critter.ground.x - turf.size.width / 2) < 46
        animal.open.pull(to: middle ? 1 : 0, tight: 9, firm: 0.9, dt)
        animal.critter.open = max(0, animal.open.at)
        pushes.append(.init(from: from, to: animal.critter.ground, velocity: CGVector(dx: pace, dy: 0), radius: 48, strength: 0.9, shedsDew: true))
        let x = animal.critter.ground.x
        if animal.critter.side > 0 ? x > turf.size.width + 60 : x < -60 {
            animal.isLeaving = true
            animal.critter.shown = 0
        }
    }
}

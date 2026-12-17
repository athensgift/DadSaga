import Foundation
import HeroArt
import Observation

/// A number that goes after its goal like a weight on a spring.
struct HarbourSpring {
    var value = 0.0, goal = 0.0, speed = 0.0

    /// `pace`: how quick, in radians a second. `damping`: 1 without a bounce.
    mutating func tick(_ dt: Double, pace: Double, damping: Double = 1) {
        speed += (pace * pace * (goal - value) - 2 * damping * pace * speed) * dt
        value += speed * dt
    }
}

/// A light that wakes when his light comes near, stays a good while, and goes down slowly by itself.
struct Ember {
    private(set) var level = 0.0
    private var left = 0.0

    var isAwake: Bool { left > 0 }

    /// True when it was asleep.
    mutating func wake(for seconds: Double) -> Bool {
        let wasAsleep = left <= 0
        left = max(left, seconds)
        return wasAsleep
    }

    mutating func tick(_ dt: Double) {
        left = max(0, left - dt)
        level += ((left > 0 ? 1 : 0) - level) * (1 - exp(-dt * (left > 0 ? 3.2 : 0.22)))
        if left <= 0, level < 0.004 { level = 0 }
    }
}

/// Dusk in a small harbour. His finger is light on the water, and whatever it passes wakes.
@MainActor @Observable
final class Harbour: Toy {
    struct Lantern { let foot: CGPoint, size: Double; var ember = Ember(); var swing = 0.0, speed = 0.0 }
    struct House { let x: Double, width: Double, height: Double, isSteep: Bool, hasChimney: Bool }
    struct Window { let place: CGPoint; let size: Double; var ember = Ember() }
    struct Star { let place: CGPoint, size: Double, rank: Double, phase: Double; var ember = Ember() }
    struct Boat {
        enum Kind: CaseIterable { case rowing, sail, fishing, awning, skiff }
        let kind: Kind
        var place: CGPoint, home: CGPoint
        var speed = CGVector.zero, ember = Ember()
        var heave = HarbourSpring(), roll = HarbourSpring(), facing = HarbourSpring()
        var hello = 9.0
    }
    struct Drop { var place: CGPoint, speed: CGVector, size: Double, floor: Double, age = 0.0 }
    struct Fish {
        var place: CGPoint, speed: CGVector, phase: Double
        var leap: Leap?
        struct Leap { let from, to: CGPoint, high: Double, seconds: Double; var time = 0.0 }
    }
    enum Teddy: Equatable { case away, sailing(isIn: Bool), moored, leaping(Double), held, hopping(Double) }

    /// The only thing the picture watches: one more for every frame.
    private(set) var frame = 0
    private(set) var dad = HarbourWaitingDad.Pose()
    /// How much light falls on him, in tenths of a tenth.
    private(set) var dadLight = 0.0

    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    @ObservationIgnored var isCalm = false
    @ObservationIgnored let sea = Sea()
    @ObservationIgnored let painter = SeaPainter()
    @ObservationIgnored private(set) var map = HarbourMap(size: .zero)

    @ObservationIgnored private(set) var lanterns: [Lantern] = []
    @ObservationIgnored private(set) var houses: [House] = []
    @ObservationIgnored private(set) var windows: [Window] = []
    @ObservationIgnored private(set) var stars: [Star] = []
    @ObservationIgnored private(set) var boats: [Boat] = []
    @ObservationIgnored private(set) var drops: [Drop] = []
    @ObservationIgnored private(set) var shoal: [Fish] = []
    @ObservationIgnored private(set) var gull = Gull()

    @ObservationIgnored private(set) var time = 0.0
    /// How deep the evening is, 0 to 1, and how much the lighthouse shines.
    @ObservationIgnored private(set) var night = 0.0
    @ObservationIgnored private(set) var lamp = 0.0
    @ObservationIgnored private(set) var turn = 2.6
    @ObservationIgnored private var tower = Ember()
    @ObservationIgnored private var isFestive = false
    @ObservationIgnored private var festive = 0.0

    // His finger, and the light that stays with it.
    @ObservationIgnored private(set) var light = CGPoint.zero
    @ObservationIgnored private(set) var power = 0.0
    @ObservationIgnored private var isDown = false
    @ObservationIgnored private var held = 0.0
    @ObservationIgnored private var moved = 0.0
    @ObservationIgnored private var sinceTick = 0.0
    @ObservationIgnored private var last = CGPoint.zero
    @ObservationIgnored private var velocity = CGVector.zero
    @ObservationIgnored private var idle = 1.5
    @ObservationIgnored private(set) var hint = (place: CGPoint.zero, power: 0.0)
    @ObservationIgnored private var hintTurn = 0.0
    @ObservationIgnored private var hintCount = 0
    @ObservationIgnored private var hintWay = (from: CGPoint.zero, to: CGPoint.zero)
    @ObservationIgnored private var sinceWave = 9.0
    @ObservationIgnored private var sinceLeap = 9.0
    @ObservationIgnored private var sinceGust = 0.0

    // The dad and the teddy.
    @ObservationIgnored private(set) var teddy = Teddy.away
    @ObservationIgnored private(set) var teddyBoat = Boat(kind: .rowing, place: .zero, home: .zero)
    @ObservationIgnored private(set) var teddyHop = HarbourSpring()
    /// How far in the teddy's boat is: 0 out of sight, 1 at the pier.
    @ObservationIgnored private var voyage = (value: 0.0, speed: 0.0)
    @ObservationIgnored private var sinceTeddy = 0.0
    @ObservationIgnored private var isAskedBack = false
    /// The teddy has come once since the lights were last down.
    @ObservationIgnored private var hasCome = false
    /// How much of the harbour is lit.
    @ObservationIgnored private var share = 0.0
    @ObservationIgnored private var look = HarbourSpring()
    @ObservationIgnored private var smile = HarbourSpring()
    @ObservationIgnored private var wave = HarbourSpring()
    @ObservationIgnored private var hold = HarbourSpring()
    @ObservationIgnored private var hug = HarbourSpring()
    @ObservationIgnored private var dangle = HarbourSpring()
    @ObservationIgnored private var waving = 9.0
    @ObservationIgnored private var hugging = 9.0

    init() {}

    // MARK: The place

    func fit(_ size: CGSize) {
        guard size.width > 10, size != map.size else { return }
        let old = map
        map = HarbourMap(size: size)
        sea.fill(size, from: map.horizon) { [map] in map.isPier($0) }
        func moved(_ point: CGPoint) -> CGPoint {
            CGPoint(x: point.x / old.size.width * size.width, y: map.horizon + (point.y - old.horizon)
                / (old.size.height - old.horizon) * (size.height - map.horizon))
        }
        build()
        if old.size.width > 10 {
            for index in boats.indices {
                let place = moved(boats[index].place)
                let stays = !map.isPier(place) && map.isBehindPier(place) == map.isBehindPier(boats[index].home)
                boats[index].place = stays ? place : boats[index].home
            }
            teddyBoat.place = map.course(voyage.value)
            gull.settle(on: gull.perch, at: perch(gull.perch))
        } else {
            teddyBoat.place = map.teddyStart
            gull.settle(on: .post, at: perch(.post))
        }
        light = CGPoint(x: size.width * 0.6, y: size.height * 0.6)
    }

    private func build() {
        let u = map.unit
        lanterns = map.lanterns.enumerated().map { index, spot in
            var lantern = Lantern(foot: spot.foot, size: spot.size)
            if lanterns.indices.contains(index) { lantern.ember = lanterns[index].ember }
            return lantern
        }
        houses = []
        windows = []
        func village(from start: Double, to end: Double, seed: Int) {
            var x = start, index = seed
            while x < end - 13 * u {
                let width = (15 + Double(index * 7 % 11)) * u, height = (9 + Double(index * 5 % 9)) * u
                houses.append(.init(x: x, width: width, height: height, isSteep: index % 3 != 0, hasChimney: index % 2 == 0))
                let count = width > 20 * u ? 2 : 1
                for part in 0..<count {
                    windows.append(.init(
                        place: CGPoint(x: x + width * (Double(part) + 0.5) / Double(count), y: map.horizon - height * 0.5),
                        size: 3.4 * u
                    ))
                }
                x += width + (index % 4 == 1 ? 15 : 2.5) * u
                index += 1
            }
        }
        for (index, range) in map.villages.enumerated() { village(from: range.lowerBound, to: range.upperBound, seed: 1 + index * 3) }
        stars = (0..<70).map { index in
            let x = chance(index, 1), y = pow(chance(index, 2), 1.25)
            return Star(
                place: CGPoint(x: x * map.size.width, y: (0.03 + y * 0.72) * map.horizon),
                size: (index % 7 == 0 ? 2.1 : 1.1 + chance(index, 3) * 0.6) * u, rank: chance(index, 4), phase: chance(index, 5)
            )
        }
        if boats.isEmpty {
            boats = zip(Boat.Kind.allCases, map.homes).map { Boat(kind: $0, place: $1, home: $1) }
            for index in boats.indices {
                let way = index.isMultiple(of: 2) ? -1.0 : 1
                boats[index].facing = HarbourSpring(value: way, goal: way)
            }
            teddyBoat.facing = HarbourSpring(value: -1, goal: -1)
            _ = teddyBoat.ember.wake(for: 1e9)
        } else {
            // A wide screen has one more, on the other side of the pier.
            let homes = map.homes
            while boats.count > homes.count { boats.removeLast() }
            for index in boats.indices { boats[index].home = homes[index] }
            for index in boats.count..<homes.count {
                boats.append(Boat(kind: Boat.Kind.allCases[index], place: homes[index], home: homes[index]))
                boats[index].facing = HarbourSpring(value: 1, goal: 1)
            }
        }
    }

    private func chance(_ index: Int, _ salt: Int) -> Double {
        let mixed = sin(Double(index) * 12.9898 + Double(salt) * 78.233) * 43758.5453
        return mixed - mixed.rounded(.down)
    }

    // MARK: His finger

    func touch(at point: CGPoint) {
        idle = 0
        guard isDown else {
            isDown = true
            held = 0
            moved = 0
            velocity = .zero
            last = point
            light = point
            power = max(power, 0.55)
            land(point)
            return
        }
        light = point
    }

    /// The first moment of a touch: what is under it answers.
    private func land(_ point: CGPoint) {
        let u = map.unit
        if away(gull.place, point, y: -24 * u * gull.size) < 34 * u * max(0.7, gull.size) {
            tap(.light(0.8))
            gull.startle(by: point)
        } else if teddy != .away, away(teddyBoat.place, point, y: -34 * map.depth(teddyBoat.place.y) * u) < 54 * map.depth(teddyBoat.place.y) * u {
            if case .sailing = teddy {
                // On its way it only bounces; on its way out it turns round and comes in again.
                teddy = .sailing(isIn: true)
                teddyHop.speed += 130 * u
                teddyBoat.roll.speed += 0.9
                tap(.medium(0.6))
            } else {
                tossTeddy()
            }
        } else if let index = boats.indices.first(where: { away(boats[$0].place, point, y: -14 * map.depth(boats[$0].place.y) * u) < 34 * u }) {
            boats[index].heave.speed += 95
            boats[index].roll.speed += boats[index].place.x < point.x ? 2.4 : -2.4
            wake(boat: index)
            tap(.medium(0.6))
        } else if map.dadArea.contains(point) {
            tap(.soft(0.8))
            switch teddy {
            case .held, .leaping, .hopping: tossTeddy()
            case .away, .sailing, .moored: waving = 0
            }
        } else if let index = lanterns.indices.first(where: { away(map.lampPlace(lanterns[$0]), point) < 30 * u }) {
            lanterns[index].speed += point.x < map.lampPlace(lanterns[index]).x ? 3.4 : -3.4
            wake(lantern: index)
        } else if away(map.lamp, point, y: 30 * u) < 46 * u {
            _ = tower.wake(for: 26)
            tap(.medium(0.7))
        } else {
            tap(.light(0.6))
        }
        if map.isWater(point) {
            sea.press(at: point, radius: 30 * u, kick: -230)
            if sinceLeap > 2.5, shoal.contains(where: { $0.leap == nil && away($0.place, point) < 50 * u }) { leap(near: point) }
        }
    }

    func lift() {
        guard isDown else { return }
        let pace = hypot(velocity.dx, velocity.dy)
        if pace > 430 * map.unit, map.isWater(light) {
            // Flung: a wave runs on where his finger was going.
            let way = CGVector(dx: velocity.dx / pace, dy: velocity.dy / pace)
            sea.roll(from: light, along: way, length: 62 * map.unit, height: min(13, 6 + pace / 220))
            tap(.medium(min(1, 0.5 + pace / 4000)))
        } else if held > 1.1, map.isWater(light) {
            leap(near: light)
        }
        isDown = false
    }

    func lose() { isDown = false }

    // MARK: Time

    func tick(_ seconds: Double) {
        guard map.size.width > 10 else { return }
        let dt = min(seconds, 1 / 20)
        time += dt
        idle += dt
        sinceWave += dt
        sinceLeap += dt
        stir(dt)
        sea.tick(dt)
        glowOn(dt)
        float(dt)
        evening(dt)
        swing(dt)
        swim(dt)
        breakOnPier()
        rain(dt)
        gull.tick(dt, light: power > 0.3 ? light : nil, isHeld: isDown, perch: { perch($0) }, map: map)
        if gull.hasLanded {
            tap(.soft(0.4))
            gull.hasLanded = false
        }
        carry(dt)
        feel(dt)
        call(dt)
        painter.draw(sea, look: seaLook, lights: lights)
        frame &+= 1
    }

    /// The water under his finger: it gives, it rings while he rests on it, and it parts in front of him as he goes.
    private func stir(_ dt: Double) {
        power += ((isDown ? 1 : 0) - power) * (1 - exp(-dt * (isDown ? 9 : 1.5)))
        let u = map.unit, from = last, to = light
        let dx = to.x - from.x, dy = to.y - from.y, way = hypot(dx, dy)
        last = to
        guard isDown else { return }
        held += dt
        let ease = 1 - exp(-dt * 24)
        velocity.dx += (dx / dt - velocity.dx) * ease
        velocity.dy += (dy / dt - velocity.dy) * ease
        moved += way
        sinceTick += way
        if sinceTick > 30 * u, map.isWater(to) {
            sinceTick = 0
            tap(.soft(min(0.6, 0.2 + way / dt / 2600)))
        }
        guard map.isWater(to) else { return }
        // In small steps along his way, so a quick stroke is one wake and not a row of dots.
        let steps = max(1, min(24, Int(way / (7 * u)) + 1)), pace = min(1300, way / dt)
        for index in 1...steps {
            let part = Double(index) / Double(steps)
            let point = CGPoint(x: from.x + dx * part, y: from.y + dy * part)
            guard map.isWater(point) else { continue }
            sea.press(at: point, radius: (17 + min(9, pace / 110)) * u, lift: -min(2.3, pace * dt * 0.32) / Double(steps).squareRoot())
            sea.shine(at: point, radius: 21 * u, (way > 0.4 ? 0.2 : 0) * min(1, way / Double(steps) / 4 + 0.3))
        }
        sea.shine(at: to, radius: 26 * u, dt * 1.4)
        // Resting, he breathes with the sea.
        sea.press(at: to, radius: 23 * u, kick: cos(held * 7.2) * 420 * dt * max(0.25, 1 - pace / 260))
    }

    /// What his light comes near, wakes.
    private func glowOn(_ dt: Double) {
        let u = map.unit
        if isDown {
            for index in lanterns.indices {
                let near = min(away(map.lampPlace(lanterns[index]), light), away(lanterns[index].foot, light))
                let reach = (34 + 34 * lanterns[index].size) * u
                guard near < reach else { continue }
                wake(lantern: index)
                // His hand stirs the air by it.
                lanterns[index].speed += max(-9, min(9, velocity.dx / 110)) * dt * (1 - near / reach) * 5
            }
            for index in boats.indices where away(boats[index].place, light, y: -10 * u) < 62 * map.depth(boats[index].place.y) * u + 12 {
                wake(boat: index)
            }
            for index in windows.indices where away(windows[index].place, light) < (isSlow ? 60 : 44) * u {
                // One after another, the nearest first.
                guard !windows[index].ember.isAwake else {
                    _ = windows[index].ember.wake(for: 30)
                    continue
                }
                let nearness = 1 - away(windows[index].place, light) / (70 * u)
                if chance(index + Int(time * 60), 7) < nearness * dt * 14, windows[index].ember.wake(for: 26 + chance(index, 8) * 20) {
                    tap(.light(0.35))
                }
            }
            if light.y < map.horizon {
                for index in stars.indices where away(stars[index].place, light) < 46 * u {
                    if stars[index].ember.wake(for: 22 + stars[index].phase * 14) { tap(.soft(0.3)) }
                }
            }
            if away(map.lamp, light) < 30 * u { _ = tower.wake(for: 26) }
            if away(gull.place, light, y: -20 * u) < 72 * u { gull.notice() }
        }
        for index in lanterns.indices { lanterns[index].ember.tick(dt) }
        for index in boats.indices { boats[index].ember.tick(dt) }
        for index in windows.indices { windows[index].ember.tick(dt) }
        for index in stars.indices {
            if isFestive, stars[index].rank < festive / 9 { _ = stars[index].ember.wake(for: 4) }
            stars[index].ember.tick(dt)
        }
        tower.tick(dt)
        teddyBoat.ember.tick(dt)
    }

    private var isSlow: Bool { hypot(velocity.dx, velocity.dy) < 420 }

    private func wake(lantern index: Int) {
        guard lanterns[index].ember.wake(for: 34 + Double(index) * 5) else { return }
        lanterns[index].speed += velocity.dx >= 0 ? 1.5 : -1.5
        tap(.light(0.9))
    }

    private func wake(boat index: Int) {
        guard boats[index].ember.wake(for: 40 + Double(index) * 6) else { return }
        // It lifts itself out of its sleep.
        boats[index].heave.speed += 42
        boats[index].roll.speed += index.isMultiple(of: 2) ? 1.1 : -1.1
        boats[index].hello = 0
        sea.press(at: boats[index].place, radius: 30 * map.unit, kick: -110)
        tap(.medium(0.5))
    }

    // MARK: The boats

    private func float(_ dt: Double) {
        let u = map.unit
        for index in boats.indices {
            var boat = boats[index]
            let size = map.depth(boat.place.y) * u
            boat.hello += dt
            var force = CGVector(dx: (boat.home.x - boat.place.x) * 0.035, dy: (boat.home.y - boat.place.y) * 0.035)
            if boat.ember.isAwake, power > 0.25, light.y > map.horizon - 10 {
                // Awake, it comes slowly to the light, and stops beside it.
                let dx = light.x - boat.place.x, dy = light.y - boat.place.y, far = max(1, hypot(dx, dy * 1.6))
                let pull = max(-1.4, min(1, (far - 74 * u) / (60 * u))) * 25 * u * power * exp(-far / (420 * u))
                force.dx += dx / far * pull
                force.dy += dy / far * pull * 0.6
            }
            for other in boats.indices where other != index {
                let dx = boat.place.x - boats[other].place.x, dy = (boat.place.y - boats[other].place.y) * 1.9
                let far = max(1, hypot(dx, dy)), room = 64 * (size + map.depth(boats[other].place.y) * u) / 1.7
                if far < room {
                    force.dx += dx / far * (room - far) * 1.5
                    force.dy += dy / far * (room - far) * 0.8
                }
            }
            if teddy != .away {
                let dx = boat.place.x - teddyBoat.place.x, dy = (boat.place.y - teddyBoat.place.y) * 1.5
                let far = max(1, hypot(dx, dy)), room = 100 * u
                if far < room {
                    force.dx += dx / far * (room - far) * 1.6
                    force.dy += dy / far * (room - far)
                }
            }
            let water = sea.surface(at: boat.place)
            // The waves carry it a little way with them.
            force.dx -= water.across * 260 * u
            force.dy -= water.down * 150 * u
            let drag = exp(-dt * 0.95)
            boat.speed.dx = (boat.speed.dx + force.dx * dt) * drag
            boat.speed.dy = (boat.speed.dy + force.dy * dt) * drag
            boat.place.x += boat.speed.dx * dt
            boat.place.y += boat.speed.dy * dt
            let isBehind = map.isBehindPier(boat.home)
            let left = isBehind ? 34 * size : map.pierEdge(at: boat.place.y) + 40 * size
            let right = isBehind ? map.pierBack(at: boat.place.y) - 36 * size : map.size.width - 26 * size
            if boat.place.x < left { boat.speed.dx += (left - boat.place.x) * 9 * dt }
            if boat.place.x > right { boat.speed.dx -= (boat.place.x - right) * 9 * dt }
            let top = map.horizon + 0.07 * map.deep, low = map.horizon + 0.66 * map.deep
            if boat.place.y < top { boat.speed.dy += (top - boat.place.y) * 9 * dt }
            if boat.place.y > low { boat.speed.dy -= (boat.place.y - low) * 9 * dt }
            ride(&boat, water, dt)
            if abs(boat.speed.dx) > 7 { boat.facing.goal = boat.speed.dx > 0 ? 1 : -1 }
            boat.facing.tick(dt, pace: 3.4)
            boats[index] = boat
        }
    }

    private func ride(_ boat: inout Boat, _ water: (height: Double, across: Double, down: Double), _ dt: Double) {
        let lull = sin(time * 1.1 + boat.home.x) * 0.9 + sin(time * 0.67 + boat.home.y) * 0.6
        boat.heave.goal = water.height * 1.25 + lull
        boat.heave.tick(dt, pace: 13, damping: 0.42)
        boat.roll.goal = max(-0.42, min(0.42, water.across * 1.25)) + sin(time * 0.83 + boat.home.y) * 0.025
        boat.roll.tick(dt, pace: 7, damping: 0.2)
        boat.roll.value = max(-0.5, min(0.5, boat.roll.value))
    }

    // MARK: The evening

    private func evening(_ dt: Double) {
        func part(_ embers: [Ember]) -> Double { embers.map(\.level).reduce(0, +) / Double(max(1, embers.count)) }
        let lit = part(lanterns.map(\.ember)) * 0.4 + part(boats.map(\.ember)) * 0.4 + part(windows.map(\.ember)) * 0.2
        share = lit
        if lit > 0.62, !isFestive {
            isFestive = true
            festive = 0
            tap(.soft(1))
        } else if lit < 0.3 {
            isFestive = false
            hasCome = false
        }
        festive += dt
        night += (min(1, 0.12 + lit * 1.15) - night) * (1 - exp(-dt * 0.42))
        let shine = max(isFestive ? 1 : 0, tower.isAwake ? 0.85 : 0)
        lamp += (shine - lamp) * (1 - exp(-dt * (shine > lamp ? 0.9 : 0.35)))
        // Once round in about fourteen seconds, and it starts and stops as slowly as a tired man turns over.
        turn = (turn + dt * 0.45 * min(1, lamp * 1.4)).truncatingRemainder(dividingBy: 2 * .pi)
        // Once for every evening, and again if he goes on playing in a long one.
        if isFestive, festive > 2.2, teddy == .away, !hasCome || (sinceTeddy > 20 && idle < 3) {
            hasCome = true
            teddy = .sailing(isIn: true)
        }
    }

    private func swing(_ dt: Double) {
        sinceGust += dt
        for index in lanterns.indices {
            var lantern = lanterns[index]
            let breeze = sin(time * 0.9 + Double(index) * 1.3) * 0.16 + sin(time * 0.37 + Double(index)) * 0.1
            lantern.speed += (-19 * lantern.swing - 0.85 * lantern.speed + breeze) * dt
            lantern.swing = max(-0.9, min(0.9, lantern.swing + lantern.speed * dt))
            lanterns[index] = lantern
        }
    }

    // MARK: The pier

    /// A wave that gets there breaks on its posts and sets the lanterns swinging.
    private func breakOnPier() {
        guard sinceWave > 0.8 else { return }
        let u = map.unit
        for part in [0.12, 0.28, 0.45, 0.62, 0.8] {
            let y = map.pierFar.y + (map.size.height - map.pierFar.y) * (1 - part)
            let point = CGPoint(x: map.pierEdge(at: y) + 9 * u, y: y)
            let high = sea.surface(at: point).height
            guard high > 3 else { continue }
            sinceWave = 0
            let much = min(1, (high - 1.6) / 6)
            splash(at: CGPoint(x: point.x - 3 * u, y: y), much: much, lean: 26)
            for index in lanterns.indices {
                lanterns[index].speed += 1.9 * much * exp(-abs(lanterns[index].foot.y - y) / (110 * u)) * (index.isMultiple(of: 2) ? -1 : 1)
            }
            tap(.medium(0.4 + 0.6 * much))
            return
        }
    }

    private func splash(at point: CGPoint, much: Double, lean: Double = 0) {
        let size = map.depth(point.y) * map.unit
        for index in 0..<Int(7 + 11 * much) {
            let one = chance(index + frame, 11), two = chance(index + frame, 12)
            drops.append(.init(
                place: CGPoint(x: point.x + (one - 0.5) * 20 * size, y: point.y),
                speed: CGVector(dx: ((one - 0.5) * 120 + lean) * size, dy: -(70 + 150 * two) * (0.55 + 0.6 * much) * size),
                size: (1.2 + 2 * two) * size, floor: point.y + (two - 0.3) * 8 * size
            ))
        }
        if drops.count > 90 { drops.removeFirst(drops.count - 90) }
    }

    private func rain(_ dt: Double) {
        for index in drops.indices {
            drops[index].age += dt
            drops[index].speed.dy += 430 * map.unit * dt
            drops[index].place.x += drops[index].speed.dx * dt
            drops[index].place.y += drops[index].speed.dy * dt
        }
        drops.removeAll { $0.speed.dy > 0 && $0.place.y > $0.floor }
    }

    // MARK: The fish

    /// They come to a light that rests, go round under it, and follow it.
    private func swim(_ dt: Double) {
        let u = map.unit, isCalling = isDown && held > 0.5 && map.isWater(light) && isSlow
        if isCalling, shoal.count < 5, shoal.isEmpty || chance(frame, 21) < dt * 2.2 {
            let from = chance(frame, 22) * 2 * .pi
            let place = CGPoint(x: light.x + cos(from) * 150 * u, y: light.y + sin(from) * 85 * u)
            if map.isWater(place) { shoal.append(.init(place: place, speed: .zero, phase: from)) }
        }
        for index in shoal.indices {
            var fish = shoal[index]
            if var leap = fish.leap {
                let before = leap.time
                leap.time += dt
                fish.leap = leap
                if before <= 0, leap.time > 0 {
                    sea.press(at: leap.from, radius: 20 * u, kick: -260)
                    splash(at: leap.from, much: 0.15)
                    tap(.light(0.9))
                }
                if leap.time >= leap.seconds {
                    fish.place = leap.to
                    fish.speed = CGVector(dx: (leap.to.x - leap.from.x) * 0.7, dy: 20)
                    fish.leap = nil
                    sea.press(at: leap.to, radius: 30 * u, kick: -330)
                    splash(at: leap.to, much: 0.5)
                    tap(.medium(0.7))
                }
                shoal[index] = fish
                continue
            }
            fish.phase += dt * (1.5 + Double(index) * 0.13)
            let ring = (34 + Double(index) * 9) * u
            let goal = CGPoint(x: light.x + cos(fish.phase) * ring, y: light.y + sin(fish.phase) * ring * 0.55)
            let dx = goal.x - fish.place.x, dy = goal.y - fish.place.y
            let scare = power < 0.25 ? -0.5 : 1
            fish.speed.dx += (dx * 5 * scare - fish.speed.dx * 3.4) * dt
            fish.speed.dy += (dy * 5 * scare - fish.speed.dy * 3.4) * dt
            let pace = hypot(fish.speed.dx, fish.speed.dy), most = 230 * u
            if pace > most { fish.speed = CGVector(dx: fish.speed.dx / pace * most, dy: fish.speed.dy / pace * most) }
            fish.place.x += fish.speed.dx * dt
            fish.place.y += fish.speed.dy * dt
            shoal[index] = fish
        }
        shoal.removeAll { fish in
            fish.leap == nil && (power < 0.05 || !map.isWater(fish.place) && away(fish.place, light) > 130 * u)
        }
        if isCalling, held > 2.4, sinceLeap > 4.2, shoal.count > 2 { leap(near: light) }
    }

    private func leap(near point: CGPoint) {
        let u = map.unit
        let ready = shoal.indices.filter { shoal[$0].leap == nil && map.isWater(shoal[$0].place) }
        for (order, index) in ready.prefix(isDown ? 1 : 3).enumerated() {
            let from = shoal[index].place
            var across = (point.x - from.x) * 2
            if abs(across) < 66 * u { across = (across < 0 ? -1 : 1) * 66 * u }
            let edge = map.pierEdge(at: from.y) + 24 * u
            let to = CGPoint(x: min(map.size.width - 14 * u, max(edge, from.x + across)), y: from.y + Double(order) * 7 * u)
            let size = map.depth(from.y)
            shoal[index].leap = .init(
                from: from, to: to, high: (62 + Double(order) * 12) * u * size, seconds: 0.82 + 0.06 * Double(order),
                time: -0.17 * Double(order)
            )
            sinceLeap = 0
        }
    }

    // MARK: The teddy and the dad

    private func carry(_ dt: Double) {
        let u = map.unit
        sinceTeddy += dt
        // Left alone, or with the lights gone down, the boat goes home with the teddy in it.
        let isQuiet = !isDown && (idle > 40 || (!isFestive && share < 0.3 && idle > 5))
        switch teddy {
        case .away: teddyBoat.facing.goal = -1
        case .sailing(let isIn):
            let goal = isIn ? 1.0 : 0, left = goal - voyage.value
            let pace = min(0.125, abs(left) * 0.62 + 0.006) * (left < 0 ? -1 : 1)
            voyage.speed += (pace - voyage.speed) * (1 - exp(-dt * 1.5))
            voyage.value = min(1, max(0, voyage.value + voyage.speed * dt))
            teddyBoat.facing.goal = isIn ? -1 : 1
            let size = map.depth(teddyBoat.place.y) * u
            if Int(time * 5) != Int((time - dt) * 5), abs(voyage.speed) > 0.02 {
                let bow = teddyBoat.place.x + 38 * size * teddyBoat.facing.value
                sea.press(
                    at: CGPoint(x: bow, y: teddyBoat.place.y + 3 * size), radius: 22 * u, kick: -90 * min(1, abs(voyage.speed) / 0.11)
                )
            }
            if abs(goal - voyage.value) < 0.0015 {
                voyage.speed = 0
                sinceTeddy = 0
                teddy = isIn ? .moored : .away
                if isIn {
                    teddyHop.speed += 70 * u
                    teddyBoat.roll.speed += 0.7
                    tap(.medium(0.7))
                }
            }
        case .moored:
            if isAskedBack {
                leapOut()
            } else if isQuiet, sinceTeddy > 1.6 {
                teddy = .sailing(isIn: false)
            }
        case .leaping(let time):
            if time + dt >= Self.leapSeconds {
                teddy = .held
                sinceTeddy = 0
                dangle.speed = 190
                hugging = 0
                tap(.medium(0.9))
            } else {
                teddy = .leaping(time + dt)
            }
        case .held:
            if isAskedBack && sinceTeddy > 0.25 || isQuiet && sinceTeddy > 2.6 { hopBack() }
        case .hopping(let time):
            let before = time < Self.openSeconds
            if before, time + dt >= Self.openSeconds { tap(.light(0.8)) }
            if time + dt >= Self.openSeconds + Self.leapSeconds {
                teddy = .moored
                sinceTeddy = 0
                teddyHop.speed -= 60 * u
                teddyBoat.heave.speed -= 70
                teddyBoat.roll.speed += 1.2
                sea.press(at: teddyBoat.place, radius: 48 * u, kick: -190)
                tap(.medium(0.8))
            } else {
                teddy = .hopping(time + dt)
            }
        }
        teddyBoat.place = map.course(voyage.value)
        teddyBoat.facing.tick(dt, pace: 2.6)
        ride(&teddyBoat, sea.surface(at: teddyBoat.place), dt)
        teddyHop.tick(dt, pace: 15, damping: 0.35)
    }

    static let leapSeconds = 0.95
    /// His arms open before it goes.
    static let openSeconds = 0.3

    private func leapOut() {
        isAskedBack = false
        teddy = .leaping(0)
        sea.press(at: teddyBoat.place, radius: 48 * map.unit, kick: -150)
        teddyBoat.roll.speed -= 0.8
        tap(.medium(0.8))
    }

    private func hopBack() {
        isAskedBack = false
        teddy = .hopping(0)
        hugging = 9
        dangle.speed -= 90
        tap(.soft(0.8))
    }

    /// The teddy was touched, in his arms or in its boat: over to the other side, at once or as soon as it has landed.
    private func tossTeddy() {
        switch teddy {
        case .moored: leapOut()
        case .held: hopBack()
        case .leaping, .hopping:
            isAskedBack = true
            tap(.soft(0.6))
        case .away, .sailing: break
        }
    }

    private func feel(_ dt: Double) {
        waving += dt
        hugging += dt
        // He looks where the light is; nothing else of him moves unless he is touched.
        let centre = map.dadFeet.x
        look.goal = power > 0.2 ? max(-1, min(1, (light.x - centre) / (170 * map.unit))) : teddy == .away ? 0.25 : teddy == .held ? 0 : 0.7
        look.tick(dt, pace: 8)
        wave.goal = waving < 2.1 ? 1 : 0
        wave.tick(dt, pace: wave.goal > 0 ? 12 : 8, damping: 0.75)
        let isCatching = if case .leaping = teddy { true } else { false }
        var isOpening = false, isHopping = false
        if case .hopping(let time) = teddy {
            isOpening = time < Self.openSeconds
            isHopping = true
        }
        // Wide open to catch it, and closed round it only when it is there.
        hold.goal = teddy == .held ? 1 : isCatching || isOpening ? 0.22 : 0
        hold.tick(dt, pace: isOpening ? 15 : 11, damping: 0.85)
        hug.goal = teddy == .held && hugging < 2.4 ? 1 : 0
        hug.tick(dt, pace: 9, damping: 0.8)
        smile.goal = waving < 2.6 || hugging < 3.2 || isCatching || isHopping ? 1 : teddy == .held ? 0.45 : 0.15 + 0.3 * lamp
        smile.tick(dt, pace: 8)
        dangle.tick(dt, pace: 6, damping: 0.13)
        var pose = HarbourWaitingDad.Pose()
        pose.look = look.value
        pose.smile = smile.value
        pose.breath = sin(time * 1.7)
        pose.sway = sin(time * 1.15)
        pose.hasClosedEyes = hugging < 2.2 && teddy == .held && hug.value > 0.4 || time.truncatingRemainder(dividingBy: 4.3) < 0.13
        pose.wave = min(1.04, max(0, wave.value))
        pose.swing = sin(waving * 9.5) * min(1, waving * 3)
        pose.hold = min(1.05, max(0, hold.value))
        pose.hug = min(1.05, max(0, hug.value))
        pose.hasTeddy = teddy == .held || isOpening
        pose.dangle = dangle.value + sin(time * 1.3) * 3
        dad = pose
        var lit = 0.0
        for lantern in lanterns {
            lit += lantern.ember.level * exp(-away(lantern.foot, map.dadFeet) / (120 * map.unit)) * 0.85
        }
        if case .moored = teddy { lit += 0.15 }
        lit += power * exp(-away(light, map.dadFeet, y: -80 * map.unit) / (120 * map.unit)) * 0.8
        let next = (min(1, lit) * 50).rounded() / 50
        if next != dadLight { dadLight = next }
    }

    // MARK: Left alone

    /// A small light is drawn over the water towards something that sleeps, as a finger would draw it, and goes out; then
    /// another, somewhere else. It never stays where it was.
    private func call(_ dt: Double) {
        guard idle > 3, !isDown else {
            hint.power *= exp(-dt * 9)
            hintTurn = 0
            return
        }
        let u = map.unit, before = hintTurn, every = 4.4, long = 2.5
        hintTurn += dt
        if before == 0 || Int(before / every) != Int(hintTurn / every) {
            let sleeping = boats.filter { !$0.ember.isAwake }.map { CGPoint(x: $0.place.x, y: $0.place.y + 26 * map.depth($0.place.y) * u) }
            let goal = sleeping.isEmpty ? CGPoint(x: map.size.width * 0.72, y: map.horizon + map.deep * 0.66)
                : sleeping[hintCount % sleeping.count]
            hintCount += 1
            let side = goal.x > map.size.width * 0.6 || map.isPier(CGPoint(x: goal.x - 70 * u, y: goal.y + 30 * u)) ? 1.0 : -1
            let start = CGPoint(x: goal.x + side * 70 * u, y: goal.y + 34 * u)
            hintWay = (map.isWater(start) && start.x < map.size.width ? start : CGPoint(x: goal.x - side * 50 * u, y: goal.y + 40 * u), goal)
            hint.power = 0
        }
        let now = hintTurn.truncatingRemainder(dividingBy: every), part = min(1, now / long), eased = part * part * (3 - 2 * part)
        hint.place = CGPoint(
            x: hintWay.from.x + (hintWay.to.x - hintWay.from.x) * eased, y: hintWay.from.y + (hintWay.to.y - hintWay.from.y) * eased
        )
        let rise = sin(part * .pi)
        hint.power = rise * rise
        if part < 1 { sea.press(at: hint.place, radius: 18 * u, kick: -240 * rise * dt) }
    }

    // MARK: For the picture

    func perch(_ perch: Gull.Perch) -> (place: CGPoint, size: Double) {
        let u = map.unit
        switch perch {
        case .post: return (map.post, 1)
        case .dad: return (CGPoint(x: map.dadFeet.x + 5 * u, y: map.dadFeet.y - 121 * u), 0.8)
        case .lantern:
            guard let lantern = lanterns.first(where: { $0.size < 0.8 }) else { return (map.post, 1) }
            return (map.poleTop(lantern), 0.56)
        case .boat:
            guard boats.count > 2 else { return (map.post, 1) }
            let boat = boats[2], size = map.depth(boat.place.y)
            return (map.point(on: boat, CGPoint(x: -12, y: -35)), size * 0.66)
        }
    }

    private var seaLook: SeaLook {
        var look = SeaLook()
        look.size = [Float(map.size.width), Float(map.size.height)]
        look.horizon = Float(map.horizon)
        look.time = Float(time)
        look.night = Float(night)
        look.unit = Float(map.unit)
        look.cell = Float(sea.cell)
        let onWater = map.isWater(light) || light.y < map.horizon ? 1 : 0.35
        look.finger = [Float(light.x), Float(light.y), Float(power * onWater * (1 + 0.05 * sin(time * 2.1))), 0]
        look.hint = [Float(hint.place.x), Float(hint.place.y), Float(hint.power * 0.62), 0]
        look.beam = [Float(map.lamp.x), Float(map.lamp.y), Float(lamp), 0]
        look.turn = Float(turn)
        return look
    }

    private var lights: [SeaLight] {
        let u = map.unit
        var all: [SeaLight] = []
        for (index, lantern) in lanterns.enumerated() where lantern.ember.level > 0 {
            let flicker = 1 + 0.05 * sin(time * 2.3 + Double(index) * 2)
            all.append(.init(
                map.lampPlace(lantern), foot: lantern.foot.y + 2, reach: 78 * lantern.size * u, level: lantern.ember.level * flicker
            ))
        }
        for boat in boats where boat.ember.level > 0 {
            let size = map.depth(boat.place.y) * u
            all.append(.init(map.lampPlace(boat), foot: boat.place.y + 5 * size, reach: 62 * size, level: boat.ember.level * 0.95))
        }
        if teddy != .away {
            let size = map.depth(teddyBoat.place.y) * u
            all.append(.init(map.lampPlace(teddyBoat, isTeddys: true), foot: teddyBoat.place.y + 9 * size, reach: 80 * size,
                level: min(1, max(0, (map.teddyStart.x - 4 * u - teddyBoat.place.x) / (34 * u)))))
        }
        for window in windows where window.ember.level > 0 {
            all.append(.init(window.place, foot: map.horizon + 1, reach: 27 * u, color: [1, 0.68, 0.32], level: window.ember.level * 0.8))
        }
        all.append(.init(map.lamp, foot: map.horizon + 2, reach: 50 * u, color: [1, 0.87, 0.58], level: 0.16 + lamp * 0.8))
        return Array(all.prefix(60))
    }

    private func away(_ one: CGPoint, _ other: CGPoint, y: Double = 0) -> Double { hypot(one.x - other.x, one.y + y - other.y) }
}

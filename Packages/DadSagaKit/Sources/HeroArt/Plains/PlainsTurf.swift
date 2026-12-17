import Foundation
import SwiftUI

/// The meadow's grass: every blade a spring of its own, with its dew. It moves only in `tick`, and is drawn row by row, so
/// that whoever is in it stands between the rows.
@MainActor
public final class PlainsTurf {
    /// What bends the grass: his hand, a knee, a hedgehog. It went from `from` to `to` since the last tick.
    public struct Push {
        var from, to: CGPoint
        /// Units a second.
        var velocity: CGVector
        var radius: Double
        /// 0 to 1.
        var strength: Double
        var shedsDew: Bool

        public init(from: CGPoint, to: CGPoint, velocity: CGVector = .zero, radius: Double, strength: Double, shedsDew: Bool) {
            self.from = from
            self.to = to
            self.velocity = velocity
            self.radius = radius
            self.strength = strength
            self.shedsDew = shedsDew
        }
    }

    struct Blade {
        let root: CGPoint
        let height, width, lean, pace, scale, dice: Double
        let tone: Int
        let hasDrop, isTall: Bool
    }

    /// How it stands now: bent across (`x`) and towards us (`y`), in radians, how fast, and the dew on it.
    struct Bend { var x = 0.0, y = 0.0, vx = 0.0, vy = 0.0, dew = 1.0 }

    struct Daisy { let blade: Int; var open = 0.0, speed = 0.0, left = 0.0, shown = 1.0 }

    private struct Drop { var x, y, vx, vy, ground, width: Double }
    private struct Ring { let centre: CGPoint; let strength: Double; var radius = 0.0 }

    struct Row { let y, scale: Double; let blades: Range<Int> }

    public private(set) var size = CGSize.zero
    private(set) var blades: [Blade] = []
    private(set) var bends: [Bend] = []
    private(set) var rows: [Row] = []
    private(set) var daisies: [Daisy] = []
    private var drops: [Drop] = []
    private var rings: [Ring] = []
    private var time = 0.0
    private var seed: UInt64 = 11
    /// How many drops are in the air.
    public var flying: Int { drops.count }

    /// The child's face, and how far from it no water flies.
    private var child = CGPoint.zero
    private var face = (at: CGPoint.zero, reach: 1.0)

    public init() {}

    /// How much of a blade is left standing where the child is: it sits on the grass, which lies flat round its legs.
    private func stands(_ x: Double, _ y: Double) -> Double {
        let size = PlainsCrawler.size * scale(at: child.y)
        let far = hypot((x - child.x) / (46 * size), (y - child.y - 5 * size) / (21 * size))
        let part = min(1, max(0, (far - 0.75) / 0.45))
        return part * part * (3 - 2 * part)
    }

    /// 1 away from the child's face, 0 near it.
    private func dry(_ x: Double, _ y: Double) -> Double {
        min(1, max(0, hypot(x - face.at.x, y - face.at.y) / face.reach * 2 - 2))
    }

    /// A small generator of its own: the same meadow every morning.
    private func random() -> Double {
        seed = seed &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
        return Double(seed >> 40) / Double(1 << 24)
    }

    // MARK: The place

    /// Where the grass begins, under the hedge.
    public static func top(in size: CGSize) -> Double { size.height * 0.215 }
    /// How large things are at `y`.
    public func scale(at y: Double) -> Double {
        let top = Self.top(in: size)
        return 0.6 + 0.62 * max(0, (y - top) / max(1, size.height - top))
    }

    public func lay(_ size: CGSize) {
        guard size != self.size, size.width > 10 else { return }
        self.size = size
        seed = 11
        blades = []
        rows = []
        var y = Self.top(in: size) + 3
        while y < size.height + 34 {
            let scale = scale(at: y), first = blades.count
            var x = -12.0
            while x < size.width + 12 {
                let isTall = random() < 0.035
                blades.append(Blade(
                    root: CGPoint(x: x + (random() - 0.5) * 8 * scale, y: y + (random() - 0.5) * 9 * scale),
                    height: (isTall ? 42 + random() * 8 : 20 + random() * 13) * scale,
                    width: (isTall ? 2.6 : 4.2 + random() * 2.4) * scale, lean: (random() - 0.5) * 0.7,
                    pace: 10.5 + random() * 4.5, scale: scale, dice: random(), tone: Int(random() * 2),
                    hasDrop: random() < 0.3, isTall: isTall
                ))
                x += 6.3 * scale
            }
            rows.append(Row(y: y, scale: scale, blades: first..<blades.count))
            y += 8.6 * scale
        }
        bends = blades.map { Bend(x: $0.lean) }
        // A dozen daisies, never in a line.
        daisies = []
        for index in 0..<13 {
            let spot = CGPoint(
                x: size.width * (0.06 + 0.88 * (Double(index) * 0.618).truncatingRemainder(dividingBy: 1)),
                y: Self.top(in: size) + (size.height - Self.top(in: size)) * (0.08 + 0.84 * random())
            )
            if let blade = blade(near: spot, isTall: false) { daisies.append(Daisy(blade: blade)) }
        }
    }

    /// The blade that grows nearest to `point`; only tall ones, for who climbs.
    public func blade(near point: CGPoint, isTall: Bool = true) -> Int? {
        var best: (index: Int, far: Double)?
        for (index, blade) in blades.enumerated() where blade.isTall == isTall {
            let far = hypot(blade.root.x - point.x, (blade.root.y - point.y) * 1.4)
            if far < best?.far ?? .infinity { best = (index, far) }
        }
        return best?.index
    }

    public func root(of blade: Int) -> CGPoint { blades[blade].root }

    /// A place on a blade, from its root (0) to its tip (1), and which way it points there.
    public func place(on blade: Int, at part: Double) -> (point: CGPoint, angle: Double) {
        let (root, bow, tip) = curve(blade)
        let rest = 1 - part
        let x = rest * rest * root.x + 2 * rest * part * bow.x + part * part * tip.x
        let y = rest * rest * root.y + 2 * rest * part * bow.y + part * part * tip.y
        let dx = rest * (bow.x - root.x) + part * (tip.x - bow.x), dy = rest * (bow.y - root.y) + part * (tip.y - bow.y)
        return (CGPoint(x: x, y: y), atan2(dx, -dy))
    }

    @inline(__always)
    private func curve(_ index: Int) -> (root: CGPoint, bow: CGPoint, tip: CGPoint) {
        let blade = blades[index], bend = bends[index]
        let square = bend.x * bend.x + bend.y * bend.y
        // Sine over the angle, and cosine, near enough up to a right angle.
        let sine = 1 - square / 6 * (1 - square / 20), cosine = 1 - square / 2 * (1 - square / 12)
        let across = bend.x * sine * blade.height, high = blade.height * (cosine - bend.y * sine * 0.45)
        let root = blade.root
        return (root, CGPoint(x: root.x + across * 0.22, y: root.y - high * 0.62 - blade.height * 0.06),
                CGPoint(x: root.x + across, y: root.y - high))
    }

    // MARK: Time

    /// A wave through the grass, from where something landed or let go.
    public func ripple(at point: CGPoint, strength: Double) {
        if rings.count > 5 { rings.removeFirst() }
        rings.append(Ring(centre: point, strength: strength))
    }

    /// How much dew was shaken off, in blades.
    public func tick(_ dt: Double, pushes: [Push], child: CGPoint, face: CGPoint, faceReach: Double) -> Int {
        self.face = (face, faceReach)
        self.child = child
        time += dt
        var shed = 0
        for index in rings.indices { rings[index].radius += dt * 300 }
        rings.removeAll { $0.radius > 250 }
        let gust = 0.55 + 0.45 * sin(time * 0.43)
        for index in blades.indices {
            let blade = blades[index]
            var bend = bends[index]
            let x = blade.root.x, y = blade.root.y
            // The breeze goes through in long waves.
            let breeze = sin(x * 0.021 + y * 0.013 - time * 1.7 + blade.dice * 0.9) * 0.1 * gust
            let pull = blade.pace * blade.pace, rub = blade.pace * (blade.isTall ? 0.22 : 0.36)
            bend.vx += ((blade.lean + breeze - bend.x) * pull - bend.vx * rub) * dt
            bend.vy += (-bend.y * pull - bend.vy * rub) * dt
            bend.x += bend.vx * dt
            bend.y += bend.vy * dt
            for ring in rings {
                let dx = x - ring.centre.x, dy = (y - ring.centre.y) * 1.4
                let far = (dx * dx + dy * dy).squareRoot()
                guard abs(far - ring.radius) < 20, far > 1 else { continue }
                let kick = ring.strength * 34 * dt * (1 - ring.radius / 250)
                bend.vx += dx / far * kick * 3
                bend.vy += dy / far * kick * 3
            }
            for push in pushes {
                let reach = push.radius * blade.scale
                // The nearest place of its way, so a quick hand leaves no gap.
                let wx = push.to.x - push.from.x, wy = push.to.y - push.from.y, length = wx * wx + wy * wy
                let part = length < 0.01 ? 1 : min(1, max(0, ((x - push.from.x) * wx + (y - push.from.y) * wy) / length))
                let dx = x - push.from.x - wx * part, dy = (y - push.from.y - wy * part) * 1.45
                guard abs(dx) < reach, abs(dy) < reach else { continue }
                let far = (dx * dx + dy * dy).squareRoot()
                guard far < reach else { continue }
                let near = 1 - far / reach, press = min(1, near * 2.1) * push.strength
                let speed = (push.velocity.dx * push.velocity.dx + push.velocity.dy * push.velocity.dy).squareRoot()
                let comb = min(1, speed / 260) * 0.85
                let away = far < 0.5 ? (x: blade.lean > 0 ? 1.0 : -1, y: 0.0) : (x: dx / far, y: dy / far)
                var wishX = away.x * (1.25 - comb * 0.55), wishY = away.y * (1.1 - comb * 0.5) + 0.12
                if speed > 1 {
                    wishX += push.velocity.dx / speed * comb
                    wishY += push.velocity.dy / speed * comb
                }
                let give = min(1, dt * 34) * press
                let toX = (wishX * press + blade.lean * (1 - press) - bend.x) * give
                let toY = (wishY * press - bend.y) * give
                bend.x += toX
                bend.y += toY
                bend.vx = bend.vx * (1 - give) + push.velocity.dx * 0.012 * give
                bend.vy = bend.vy * (1 - give) + push.velocity.dy * 0.012 * give
                if push.shedsDew, press > 0.3, bend.dew > 0.25 {
                    if bend.dew > 0.6 {
                        shed += 1
                        spray(blade, push.velocity)
                    }
                    bend.dew = 0
                }
            }
            let square = bend.x * bend.x + bend.y * bend.y
            if square > 1.9 {
                let less = (1.9 / square).squareRoot()
                bend.x *= less
                bend.y *= less
            }
            // Back in about half a minute, each blade in its own time.
            bend.dew = min(1, bend.dew + dt * (0.02 + 0.035 * blade.dice))
            bends[index] = bend
        }
        follow(dt)
        openDaisies(dt, pushes, child)
        return shed
    }

    private func spray(_ blade: Blade, _ velocity: CGVector) {
        guard drops.count < 170, random() < (blade.hasDrop ? 0.75 : 0.16) else { return }
        let scale = blade.scale, way = (random() - 0.5) * 150
        let drop = Drop(
            x: blade.root.x, y: blade.root.y - blade.height * 0.8, vx: velocity.dx * (0.15 + random() * 0.3) + way * scale,
            vy: (min(0, velocity.dy * 0.2) - 95 - random() * 150) * scale, ground: blade.root.y - 4 * scale,
            width: (2.2 + random() * 2.8) * scale
        )
        // One whose way goes by the child's face never leaves the grass.
        for step in 0...14 {
            let after = Double(step) * 0.07, y = drop.y + drop.vy * after + 215 * after * after
            if y > drop.ground + 10 { break }
            if dry(drop.x + drop.vx * after, y) < 1 { return }
        }
        drops.append(drop)
    }

    private func follow(_ dt: Double) {
        for index in drops.indices {
            drops[index].vy += 430 * dt
            drops[index].x += drops[index].vx * dt
            drops[index].y += drops[index].vy * dt
        }
        drops.removeAll { ($0.vy > 0 && $0.y > $0.ground) || dry($0.x, $0.y) <= 0 }
    }

    /// They open where he strokes, and close again by themselves.
    private func openDaisies(_ dt: Double, _ pushes: [Push], _ child: CGPoint) {
        for index in daisies.indices {
            let root = blades[daisies[index].blade].root
            for push in pushes where push.shedsDew && hypot(root.x - push.to.x, (root.y - push.to.y) * 1.3) < push.radius * 1.15 {
                daisies[index].left = 26
            }
            daisies[index].left -= dt
            // No flower within the child's reach: it ducks into the grass until the child has gone.
            let isNear = hypot(root.x - child.x, root.y - child.y) < 100 * scale(at: child.y)
            daisies[index].shown += ((isNear ? 0 : 1) - daisies[index].shown) * (1 - exp(-dt * (isNear ? 7 : 1.5)))
            let wish = daisies[index].left > 0 ? 1.0 : 0
            daisies[index].speed += ((wish - daisies[index].open) * (wish > 0 ? 60 : 4) - daisies[index].speed * (wish > 0 ? 8 : 4)) * dt
            daisies[index].open += daisies[index].speed * dt
        }
    }

    // MARK: What is drawn of it

    /// Whom the grass covers up to the knees: where it stands, how wide it is and how high it shows over the grass.
    struct Standing { let place: CGPoint; let half, high: Double }

    /// Every blade, or only those in front of somebody and not over somebody nearer.
    func blades(inFrontOf standing: [Standing]?, into list: inout [PlainsBladeInstance]) {
        list.removeAll(keepingCapacity: true)
        guard !rows.isEmpty else { return }
        let top = Self.top(in: size), high = size.height - top
        for row in rows {
            var near: [Standing] = [], nearer: [Standing] = []
            if let standing {
                near = standing.filter { row.y + 6 * row.scale > $0.place.y && row.y - $0.place.y < 62 * row.scale }
                if near.isEmpty { continue }
                nearer = standing.filter { row.y < $0.place.y }
            }
            for index in row.blades {
                let blade = blades[index], bend = bends[index], x = blade.root.x, y = blade.root.y
                if standing != nil {
                    guard near.contains(where: { y > $0.place.y && abs(x - $0.place.x) < $0.half + 34 * blade.scale }),
                          !nearer.contains(where: { y < $0.place.y && abs(x - $0.place.x) < $0.half && $0.place.y - y < $0.high + blade.height })
                    else { continue }
                }
                let stands = stands(x, y)
                guard stands > 0.02 else { continue }
                list.append(PlainsBladeInstance(
                    root: SIMD2(Float(x), Float(y)), bend: SIMD2(Float(bend.x), Float(bend.y)), height: Float(blade.height * stands),
                    width: Float(blade.width * min(1, stands * 2)), dew: Float(bend.dew), dice: Float(blade.dice), tone: Float(blade.tone),
                    drop: blade.hasDrop ? Float(stands * dry(x + bend.x * blade.height * 0.8, y - blade.height * 0.8)) : 0, tall: blade.isTall ? 1 : 0, depth: Float((y - top) / high)
                ))
            }
        }
    }

    /// The daisies, those behind `line` or those in front of it.
    func daisies(where shows: (CGPoint) -> Bool, into list: inout [PlainsOvalInstance]) {
        for daisy in daisies where shows(blades[daisy.blade].root) { add(daisy, &list) }
    }

    private func add(_ daisy: Daisy, _ list: inout [PlainsOvalInstance]) {
        let blade = blades[daisy.blade], bend = bends[daisy.blade], scale = blade.scale * (0.2 + 0.8 * daisy.shown)
        guard daisy.shown > 0.03 else { return }
        let open = max(0, daisy.open), shut = 1 - min(1, open), high = 27 * scale
        let tip = CGPoint(x: blade.root.x + bend.x * high * 0.8, y: blade.root.y - high * (1.1 - min(1, abs(bend.x)) * 0.5 - bend.y * 0.25))
        // Its stem is a thin oval.
        let dx = tip.x - blade.root.x, dy = tip.y - blade.root.y
        list.append(.init(x: (tip.x + blade.root.x) / 2, y: (tip.y + blade.root.y) / 2, width: hypot(dx, dy), height: 2 * scale,
                          turn: atan2(dy, dx), color: SIMD4(0.40, 0.66, 0.30, 1)))
        let lean = bend.x * 0.6
        func petal(_ x: Double, _ y: Double, _ width: Double, _ height: Double, _ turn: Double, _ color: SIMD4<Float>) {
            let cosine = cos(lean) * scale, sine = sin(lean) * scale
            list.append(.init(x: tip.x + x * cosine - y * sine, y: tip.y + x * sine + y * cosine, width: width * scale, height: height * scale,
                              turn: turn + lean, color: color))
        }
        // Closed it is a small bud; open it looks up at the sun.
        let petals = 11, bud = Float(shut)
        for pass in 0..<2 {
            for index in stride(from: pass, to: petals, by: 2) {
                let around = Double(index) / Double(petals) * 2 * .pi, out = 1.6 + 5 * open
                petal(cos(around) * out, sin(around) * out * 0.64 - shut * 2.5, 4 + 4.2 * open, 2.6 + 1.4 * min(1, open),
                      atan2(sin(around) * 0.64, cos(around)) * (1 - shut) + shut * .pi / 2,
                      pass == 0 ? SIMD4(0.90, 0.89 - bud * 0.22, 0.93 - bud * 0.1, 1) : SIMD4(1, 1 - bud * 0.16, 1 - bud * 0.08, 1))
            }
        }
        petal(0, 0.5 - shut * 1.5, 6 * min(1, open + 0.1), 4.6 * min(1, open + 0.1), 0, SIMD4(0.93, 0.66, 0.14, 1))
        petal(0, -shut * 1.5, 5.4 * min(1, open + 0.1), 3.8 * min(1, open + 0.1), 0, SIMD4(1, 0.82, 0.25, 1))
    }

    /// The drops in the air, each a short streak with the light in it.
    func drops(where shows: (CGPoint) -> Bool, into list: inout [PlainsOvalInstance]) {
        for drop in drops where shows(CGPoint(x: drop.x, y: drop.ground)) {
            let speed = hypot(drop.vx, drop.vy), small = dry(drop.x, drop.y)
            list.append(.init(x: drop.x, y: drop.y, width: (drop.width * 1.5 + speed * 0.014) * small, height: drop.width * 1.5 * small, turn: atan2(drop.vy, drop.vx),
                              color: SIMD4(0.80, 0.93, 0.98, 1), isWater: true))
        }
    }

    var clock: Double { time }
}

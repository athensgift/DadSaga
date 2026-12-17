import Foundation
import SwiftUI

/// The meadow's grass: every blade a spring of its own, with its dew. It moves only in `tick`, and is drawn row by row, so
/// that whoever is in it stands between the rows.
@MainActor
public final class PlainsTurf {
    /// What bends the grass: his hand, a knee, a hedgehog. It went from `from` to `end` since the last tick.
    public struct Push {
        var from, end: CGPoint
        /// Units a second.
        var velocity: CGVector
        var radius: Double
        /// 0 to 1.
        var strength: Double
        var shedsDew: Bool

        public init(
            from: CGPoint, to end: CGPoint, velocity: CGVector = .zero, radius: Double, strength: Double, shedsDew: Bool
        ) {
            self.from = from
            self.end = end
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
    struct Bend { var x = 0.0, y = 0.0, speedX = 0.0, speedY = 0.0, dew = 1.0 }

    struct Daisy { let blade: Int; var open = 0.0, speed = 0.0, left = 0.0, shown = 1.0 }

    private struct Drop { var x, y, speedX, speedY, ground, width: Double }
    private struct Ring { let centre: CGPoint; let strength: Double; var radius = 0.0 }

    private struct Curve { let root, bow, tip: CGPoint }

    struct Row { let y, scale: Double; let blades: Range<Int> }

    public private(set) var size = CGSize.zero
    private(set) var blades: [Blade] = []
    private(set) var bends: [Bend] = []
    private(set) var rows: [Row] = []
    private(set) var daisies: [Daisy] = []
    private var drops: [Drop] = []
    private var rings: [Ring] = []
    private var time = 0.0
    /// Reduce Motion: no breeze, and no glint that comes and goes.
    public var isStill = false
    private var seed: UInt64 = 11
    var clock: Double { time }
    /// How many drops are in the air.
    public var flying: Int { drops.count }

    /// The child's face, and how far from it no water flies.
    private(set) var child = CGPoint.zero
    private var face = (at: CGPoint.zero, reach: 1.0)

    /// How much further apart than in the picture its blades grow.
    private let spacing: Double

    /// `spacing`: 1 in the picture; more where nobody looks at it and hours must pass quickly.
    public init(spacing: Double = 1) { self.spacing = spacing }

    /// 1 away from the child's face, 0 near it.
    func dry(_ x: Double, _ y: Double) -> Double {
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

    /// Where `point` of a meadow of `size` is on one of `other`: as far across, and as far down the grass.
    public static func moved(_ point: CGPoint, from size: CGSize, to other: CGSize) -> CGPoint {
        let top = top(in: size), otherTop = Self.top(in: other)
        return CGPoint(
            x: point.x / size.width * other.width,
            y: otherTop + (point.y - top) / (size.height - top) * (other.height - otherTop)
        )
    }

    /// Grows the meadow for a screen of `size`. One that was there goes on in the new size: its dew and its daisies.
    public func lay(_ size: CGSize) {
        guard size != self.size, size.width > 10 else { return }
        let old = (size: self.size, rows: rows, bends: bends, daisies: daisies.map { (daisy: $0, root: blades[$0.blade].root) })
        grow(size)
        guard !old.rows.isEmpty else { return plantDaisies() }
        for (index, row) in rows.enumerated() {
            let before = old.rows[index * old.rows.count / rows.count].blades
            for (place, blade) in row.blades.enumerated() {
                bends[blade].dew = old.bends[before.lowerBound + place * before.count / row.blades.count].dew
            }
        }
        daisies = old.daisies.compactMap { daisy, root in
            blade(near: Self.moved(root, from: old.size, to: size), isTall: false).map {
                Daisy(blade: $0, open: daisy.open, speed: daisy.speed, left: daisy.left, shown: daisy.shown)
            }
        }
        rings = []
        drops = []
    }

    private func grow(_ size: CGSize) {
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
                x += 6.3 * scale * spacing
            }
            rows.append(Row(y: y, scale: scale, blades: first..<blades.count))
            y += 8.6 * scale * spacing
        }
        bends = blades.map { Bend(x: $0.lean) }
    }

    /// A dozen of them, never in a line.
    private func plantDaisies() {
        for index in 0..<13 {
            let spot = CGPoint(
                x: size.width * (0.06 + 0.88 * (Double(index) * 0.618).truncatingRemainder(dividingBy: 1)),
                y: Self.top(in: size) + (size.height - Self.top(in: size)) * (0.08 + 0.84 * random())
            )
            if let blade = blade(near: spot, isTall: false) { daisies.append(Daisy(blade: blade)) }
        }
    }

    // MARK: Time

    /// A wave through the grass, from where something landed or let go.
    public func ripple(at point: CGPoint, strength: Double) {
        if rings.count > 5 { rings.removeFirst() }
        rings.append(Ring(centre: point, strength: strength))
    }

    /// How much dew was shaken off, in blades.
    public func tick(_ seconds: Double, pushes: [Push], child: CGPoint, face: CGPoint, faceReach: Double) -> Int {
        self.face = (face, faceReach)
        self.child = child
        if !isStill { time += seconds }
        var shed = 0
        for index in rings.indices { rings[index].radius += seconds * 300 }
        rings.removeAll { $0.radius > 250 }
        let gust = isStill ? 0 : 0.55 + 0.45 * sin(time * 0.43)
        for index in blades.indices {
            let blade = blades[index]
            var bend = bends[index]
            // The breeze goes through in long waves.
            let wave = blade.root.x * 0.021 + blade.root.y * 0.013 - time * 1.7 + blade.dice * 0.9
            spring(&bend, blade, breeze: sin(wave) * 0.1 * gust, seconds)
            for ring in rings { swing(&bend, blade, ring, seconds) }
            for push in pushes where press(&bend, blade, push, seconds) && push.shedsDew && bend.dew > 0.25 {
                if bend.dew > 0.6 {
                    shed += 1
                    spray(blade, push.velocity)
                }
                bend.dew = 0
            }
            let square = bend.x * bend.x + bend.y * bend.y
            if square > 1.9 {
                let less = (1.9 / square).squareRoot()
                bend.x *= less
                bend.y *= less
            }
            // Back in about half a minute, each blade in its own time.
            bend.dew = min(1, bend.dew + seconds * (0.02 + 0.035 * blade.dice))
            bends[index] = bend
        }
        follow(seconds)
        openDaisies(seconds, pushes, child)
        return shed
    }

    @inline(__always)
    private func spring(_ bend: inout Bend, _ blade: Blade, breeze: Double, _ seconds: Double) {
        let pull = blade.pace * blade.pace, rub = blade.pace * (blade.isTall ? 0.22 : 0.36)
        bend.speedX += ((blade.lean + breeze - bend.x) * pull - bend.speedX * rub) * seconds
        bend.speedY += (-bend.y * pull - bend.speedY * rub) * seconds
        bend.x += bend.speedX * seconds
        bend.y += bend.speedY * seconds
    }

    @inline(__always)
    private func swing(_ bend: inout Bend, _ blade: Blade, _ ring: Ring, _ seconds: Double) {
        let across = blade.root.x - ring.centre.x, down = (blade.root.y - ring.centre.y) * 1.4
        let far = (across * across + down * down).squareRoot()
        guard abs(far - ring.radius) < 20, far > 1 else { return }
        let kick = ring.strength * 34 * seconds * (1 - ring.radius / 250)
        bend.speedX += across / far * kick * 3
        bend.speedY += down / far * kick * 3
    }

    /// Whether it bent the blade enough to shake it.
    @inline(__always)
    private func press(_ bend: inout Bend, _ blade: Blade, _ push: Push, _ seconds: Double) -> Bool {
        let reach = push.radius * blade.scale, x = blade.root.x, y = blade.root.y
        // The nearest place of its way, so a quick hand leaves no gap.
        let wayX = push.end.x - push.from.x, wayY = push.end.y - push.from.y, length = wayX * wayX + wayY * wayY
        let part = length < 0.01 ? 1 : min(1, max(0, ((x - push.from.x) * wayX + (y - push.from.y) * wayY) / length))
        let across = x - push.from.x - wayX * part, down = (y - push.from.y - wayY * part) * 1.45
        guard abs(across) < reach, abs(down) < reach else { return false }
        let far = (across * across + down * down).squareRoot()
        guard far < reach else { return false }
        let near = 1 - far / reach, press = min(1, near * 2.1) * push.strength
        let speed = (push.velocity.dx * push.velocity.dx + push.velocity.dy * push.velocity.dy).squareRoot()
        let comb = min(1, speed / 260) * 0.85
        let away = far < 0.5 ? (x: blade.lean > 0 ? 1.0 : -1, y: 0.0) : (x: across / far, y: down / far)
        var wishX = away.x * (1.25 - comb * 0.55), wishY = away.y * (1.1 - comb * 0.5) + 0.12
        if speed > 1 {
            wishX += push.velocity.dx / speed * comb
            wishY += push.velocity.dy / speed * comb
        }
        let give = min(1, seconds * 34) * press
        bend.x += (wishX * press + blade.lean * (1 - press) - bend.x) * give
        bend.y += (wishY * press - bend.y) * give
        bend.speedX = bend.speedX * (1 - give) + push.velocity.dx * 0.012 * give
        bend.speedY = bend.speedY * (1 - give) + push.velocity.dy * 0.012 * give
        return press > 0.3
    }

    private func spray(_ blade: Blade, _ velocity: CGVector) {
        guard drops.count < 170, random() < (blade.hasDrop ? 0.75 : 0.16) else { return }
        let scale = blade.scale, way = (random() - 0.5) * 150
        let drop = Drop(
            x: blade.root.x, y: blade.root.y - blade.height * 0.8,
            speedX: velocity.dx * (0.15 + random() * 0.3) + way * scale,
            speedY: (min(0, velocity.dy * 0.2) - 95 - random() * 150) * scale, ground: blade.root.y - 4 * scale,
            width: (2.2 + random() * 2.8) * scale
        )
        // One whose way goes by the child's face never leaves the grass.
        for step in 0...14 {
            let after = Double(step) * 0.07, y = drop.y + drop.speedY * after + 215 * after * after
            if y > drop.ground + 10 { break }
            if dry(drop.x + drop.speedX * after, y) < 1 { return }
        }
        drops.append(drop)
    }

    private func follow(_ seconds: Double) {
        for index in drops.indices {
            drops[index].speedY += 430 * seconds
            drops[index].x += drops[index].speedX * seconds
            drops[index].y += drops[index].speedY * seconds
        }
        drops.removeAll { ($0.speedY > 0 && $0.y > $0.ground) || dry($0.x, $0.y) <= 0 }
    }

    /// They open where he strokes, and close again by themselves.
    private func openDaisies(_ seconds: Double, _ pushes: [Push], _ child: CGPoint) {
        for index in daisies.indices {
            let root = blades[daisies[index].blade].root
            let isStroked = pushes.contains { push in
                push.shedsDew && hypot(root.x - push.end.x, (root.y - push.end.y) * 1.3) < push.radius * 1.15
            }
            daisies[index].left = (isStroked ? 26 : daisies[index].left) - seconds
            // No flower within the child's reach: it ducks into the grass until the child has gone.
            let isNear = hypot(root.x - child.x, root.y - child.y) < 100 * scale(at: child.y)
            daisies[index].shown += ((isNear ? 0 : 1) - daisies[index].shown) * (1 - exp(-seconds * (isNear ? 7 : 1.5)))
            let wish = daisies[index].left > 0 ? 1.0 : 0, pull = (wish - daisies[index].open) * (wish > 0 ? 60 : 4)
            daisies[index].speed += (pull - daisies[index].speed * (wish > 0 ? 8 : 4)) * seconds
            daisies[index].open += daisies[index].speed * seconds
        }
    }
}

// MARK: One blade, for who climbs it

extension PlainsTurf {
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
        let curve = curve(blade), root = curve.root, bow = curve.bow, tip = curve.tip, rest = 1 - part
        let x = rest * rest * root.x + 2 * rest * part * bow.x + part * part * tip.x
        let y = rest * rest * root.y + 2 * rest * part * bow.y + part * part * tip.y
        let across = rest * (bow.x - root.x) + part * (tip.x - bow.x)
        let down = rest * (bow.y - root.y) + part * (tip.y - bow.y)
        return (CGPoint(x: x, y: y), atan2(across, -down))
    }

    @inline(__always)
    private func curve(_ index: Int) -> Curve {
        let blade = blades[index], bend = bends[index]
        let square = bend.x * bend.x + bend.y * bend.y
        // Sine over the angle, and cosine, near enough up to a right angle.
        let sine = 1 - square / 6 * (1 - square / 20), cosine = 1 - square / 2 * (1 - square / 12)
        let across = bend.x * sine * blade.height, high = blade.height * (cosine - bend.y * sine * 0.45)
        let root = blade.root
        return Curve(
            root: root, bow: CGPoint(x: root.x + across * 0.22, y: root.y - high * 0.62 - blade.height * 0.06),
            tip: CGPoint(x: root.x + across, y: root.y - high)
        )
    }
}

// MARK: What is drawn of it besides the blades

extension PlainsTurf {
    /// The daisies, those behind `line` or those in front of it.
    func daisies(where shows: (CGPoint) -> Bool, into list: inout [PlainsOvalInstance]) {
        for daisy in daisies where shows(blades[daisy.blade].root) { add(daisy, &list) }
    }

    private func add(_ daisy: Daisy, _ list: inout [PlainsOvalInstance]) {
        guard daisy.shown > 0.03 else { return }
        let blade = blades[daisy.blade], bend = bends[daisy.blade], scale = blade.scale * (0.2 + 0.8 * daisy.shown)
        let open = max(0, daisy.open), shut = 1 - min(1, open), high = 27 * scale
        let tip = CGPoint(
            x: blade.root.x + bend.x * high * 0.8,
            y: blade.root.y - high * (1.1 - min(1, abs(bend.x)) * 0.5 - bend.y * 0.25)
        )
        // Its stem is a thin oval.
        let across = tip.x - blade.root.x, down = tip.y - blade.root.y
        list.append(.init(
            x: (tip.x + blade.root.x) / 2, y: (tip.y + blade.root.y) / 2, width: hypot(across, down), height: 2 * scale,
            turn: atan2(down, across), color: SIMD4(0.40, 0.66, 0.30, 1)
        ))
        let lean = bend.x * 0.6, cosine = cos(lean) * scale, sine = sin(lean) * scale
        func petal(_ x: Double, _ y: Double, _ size: CGSize, turn: Double = 0, _ color: SIMD4<Float>) {
            list.append(.init(
                x: tip.x + x * cosine - y * sine, y: tip.y + x * sine + y * cosine, width: size.width * scale,
                height: size.height * scale, turn: turn + lean, color: color
            ))
        }
        // Closed it is a small bud; open it looks up at the sun.
        let petals = 11, bud = Float(shut)
        for pass in 0..<2 {
            let color: SIMD4<Float> = pass == 0
                ? SIMD4(0.90, 0.89 - bud * 0.22, 0.93 - bud * 0.1, 1) : SIMD4(1, 1 - bud * 0.16, 1 - bud * 0.08, 1)
            for index in stride(from: pass, to: petals, by: 2) {
                let around = Double(index) / Double(petals) * 2 * .pi, out = 1.6 + 5 * open
                petal(
                    cos(around) * out, sin(around) * out * 0.64 - shut * 2.5,
                    CGSize(width: 4 + 4.2 * open, height: 2.6 + 1.4 * min(1, open)),
                    turn: atan2(sin(around) * 0.64, cos(around)) * (1 - shut) + shut * .pi / 2, color
                )
            }
        }
        let eye = min(1, open + 0.1)
        petal(0, 0.5 - shut * 1.5, CGSize(width: 6 * eye, height: 4.6 * eye), SIMD4(0.93, 0.66, 0.14, 1))
        petal(0, -shut * 1.5, CGSize(width: 5.4 * eye, height: 3.8 * eye), SIMD4(1, 0.82, 0.25, 1))
    }

    /// The drops in the air, each a short streak with the light in it.
    func drops(where shows: (CGPoint) -> Bool, into list: inout [PlainsOvalInstance]) {
        for drop in drops where shows(CGPoint(x: drop.x, y: drop.ground)) {
            let speed = hypot(drop.speedX, drop.speedY), small = dry(drop.x, drop.y)
            list.append(.init(
                x: drop.x, y: drop.y, width: (drop.width * 1.5 + speed * 0.014) * small, height: drop.width * 1.5 * small,
                turn: atan2(drop.speedY, drop.speedX), color: SIMD4(0.80, 0.93, 0.98, 1), isWater: true
            ))
        }
    }
}

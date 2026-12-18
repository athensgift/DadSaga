import Foundation

/// The meadow's grass as it stands: every blade, how it bends, its dew, its daisies and the drops in the air. It is drawn row
/// by row, so that whoever is in it stands between the rows. It moves only as the toy's turf moves it (ADR-0146 §2).
public struct PlainsGrass {
    package struct Blade {
        package let root: CGPoint
        package let height, width, lean, pace, scale, dice: Double
        package let tone: Int
        package let hasDrop, isTall: Bool
    }

    /// How it stands now: bent across (`x`) and towards us (`y`), in radians, how fast, and the dew on it.
    package struct Bend {
        package var x = 0.0, y = 0.0, speedX = 0.0, speedY = 0.0, dew = 1.0
    }

    package struct Daisy {
        package let blade: Int
        package var open = 0.0, speed = 0.0, left = 0.0, shown = 1.0

        package init(blade: Int, open: Double = 0, speed: Double = 0, left: Double = 0, shown: Double = 1) {
            self.blade = blade
            self.open = open
            self.speed = speed
            self.left = left
            self.shown = shown
        }
    }

    package struct Drop {
        package var x, y, speedX, speedY, ground, width: Double

        package init(x: Double, y: Double, speedX: Double, speedY: Double, ground: Double, width: Double) {
            self.x = x
            self.y = y
            self.speedX = speedX
            self.speedY = speedY
            self.ground = ground
            self.width = width
        }
    }

    private struct Curve { let root, bow, tip: CGPoint }

    package struct Row {
        package let y, scale: Double
        package let blades: Range<Int>
    }

    public private(set) var size = CGSize.zero
    package private(set) var blades: [Blade] = []
    package var bends: [Bend] = []
    package private(set) var rows: [Row] = []
    package var daisies: [Daisy] = []
    package var drops: [Drop] = []
    /// Seconds of breeze and glint so far.
    package var clock = 0.0
    private var seed: UInt64 = 11

    /// The child's face, and how far from it no water flies.
    package var child = CGPoint.zero
    package var face = (at: CGPoint.zero, reach: 1.0)

    /// How much further apart than in the picture its blades grow.
    private let spacing: Double

    /// `spacing`: 1 in the picture; more where nobody looks at it and hours must pass quickly.
    package init(spacing: Double = 1) { self.spacing = spacing }

    /// 1 away from the child's face, 0 near it.
    package func dry(_ x: Double, _ y: Double) -> Double {
        min(1, max(0, hypot(x - face.at.x, y - face.at.y) / face.reach * 2 - 2))
    }

    /// A small generator of its own: the same meadow every morning.
    package mutating func random() -> Double {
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

    /// Grows a new meadow for a screen of `size`, upright and with all its dew, with no daisies yet.
    package mutating func grow(_ size: CGSize) {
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
    package mutating func plantDaisies() {
        for index in 0..<13 {
            let spot = CGPoint(
                x: size.width * (0.06 + 0.88 * (Double(index) * 0.618).truncatingRemainder(dividingBy: 1)),
                y: Self.top(in: size) + (size.height - Self.top(in: size)) * (0.08 + 0.84 * random())
            )
            if let blade = blade(near: spot, isTall: false) { daisies.append(Daisy(blade: blade)) }
        }
    }
}

// MARK: One blade, for who climbs it

extension PlainsGrass {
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

extension PlainsGrass {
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
    package func drops(where shows: (CGPoint) -> Bool, into list: inout [PlainsOvalInstance]) {
        for drop in drops where shows(CGPoint(x: drop.x, y: drop.ground)) {
            let speed = hypot(drop.speedX, drop.speedY), small = dry(drop.x, drop.y)
            list.append(.init(
                x: drop.x, y: drop.y, width: (drop.width * 1.5 + speed * 0.014) * small, height: drop.width * 1.5 * small,
                turn: atan2(drop.speedY, drop.speedX), color: SIMD4(0.80, 0.93, 0.98, 1), isWater: true
            ))
        }
    }
}

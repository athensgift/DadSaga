import SwiftUI

/// One of his answers: his stars and his lines, and the thing that has grown on them. It owns them from then on.
@MainActor
final class Figure {
    let kind: Kind
    let arrival: Arrival
    private let fit: Fit
    private let stars: [CGPoint]
    private let visits: [Int]
    private let window: CGRect
    private let starsEnd: [CGPoint]
    /// Each stroke as it lies on his lines before it swells out of them.
    private var starts: [Part: [[CGPoint]]] = [:]
    private let body: [CGPoint]
    private let seams: [(Int, Int)]

    private(set) var age = 0.0
    private var spot: PointSpring
    private var size = Spring(1)
    /// Where it is and how big, once it is whole: his own place, moved only as much as the window asks.
    private let settled: CGPoint
    private let settledSize: Double
    private(set) var isParked = false
    private var goal: (CGPoint, Double)?
    var isDim = false
    private var shown = 1.0

    // Its one thing.
    private var act: Double?
    private var turn = 0
    private(set) var pokes = 0
    private var isHis = false
    private var cap = Spring(0), roll = Spring(0), open = Spring(0), swell = Spring(0), squash = Spring(0)
    private var push = PointSpring(.zero)
    private var puffs: [Puff] = []
    private var snores = 0
    private var actEnd = 0.0
    var onFeel: ((Feel) -> Void)?
    private var didLand = false

    private enum Part { case body, rays, cap, brim, pillow }

    /// A snored star, or one more cloud.
    private struct Puff {
        var at: PointSpring
        let to: CGPoint
        let size: Double
        let life: Double
        var age = 0.0
    }

    static let growing = 1.25

    init(_ kind: Kind, arrival: Arrival, stars: [CGPoint], visits: [Int], window: CGRect) {
        self.kind = kind
        self.arrival = arrival
        self.window = window
        let fit = Fit(kind, arrival, stars: stars)
        self.fit = fit
        let local = stars.map(fit.local)
        self.stars = local
        self.visits = visits
        let way = visits.map { local[$0] }
        var known: Set<[Int]> = []
        seams = zip(visits, visits.dropFirst()).filter { known.insert([min($0, $1), max($0, $1)]).inserted }

        // The body's outline, starting where his line starts when the stars are to slide along it.
        var body = Shapes.body(kind)
        var ends = local
        func onLines(_ points: [CGPoint]) -> [CGPoint] { points.map { fit.place($0).nearest(on: way) } }
        if arrival == .slid {
            let rim = body.map(fit.place)
            let n = rim.count, m = way.count
            // Along the sun his stars stay on the part that shows: the rest goes under the cap.
            let gap = kind == .sun ? 0.60 * Double(n) / Double(m - 1) : Double(n) / Double(m)
            var best = (0, 1), least = Double.infinity
            for start in stride(from: 0, to: n, by: 4) {
                for side in [1, -1] {
                    if kind == .sun, start != (side > 0 ? n - n / 20 : n * 11 / 20) { continue }
                    let far = way.indices.map { way[$0].distance(to: rim[((start + side * Int(Double($0) * gap)) % n + n) % n]) }.reduce(0) { $0 + $1 * $1 }
                    if far < least { least = far; best = (start, side) }
                }
            }
            let order = (0..<n).map { ((best.0 + best.1 * $0) % n + n) % n }
            body = order.map { body[$0] }
            // Each of his lines becomes its part of the outline. The last part, which he didn't draw, grows from the last star.
            starts[.body] = [(0..<n).map { index in
                let at = Double(index) / gap, from = Int(at)
                return from >= m - 1 ? way[m - 1] : way[from].mixed(way[from + 1], at - Double(from))
            }]
            for star in local.indices {
                if let first = visits.firstIndex(of: star) { ends[star] = fit.place(body[min(Int((Double(first) * gap).rounded()), n - 1)]) }
            }
        } else {
            starts[.body] = [onLines(body)]
        }
        self.body = body
        starsEnd = ends
        // Neighbours may come from lines far apart, on a scribble: smoothed, they leave as one cloth and not as teeth.
        func cloth(_ points: [CGPoint]) -> [CGPoint] {
            let on = onLines(points)
            return on.indices.map { index in
                let near = on[max(0, index - 5)...min(on.count - 1, index + 5)]
                return near.reduce(.zero, +) * (1 / Double(near.count))
            }
        }
        starts[.rays] = Shapes.rays.map(onLines)
        starts[.cap] = [cloth(Shapes.cap)]
        starts[.brim] = [cloth(Shapes.brim)]
        starts[.pillow] = [cloth(Shapes.pillow)]

        // The whole of it stays inside the window.
        let outside: [CGPoint] = switch kind {
        case .sun: body + Shapes.rays.flatMap(\.self) + Shapes.cap + [Shapes.tip * 1.08]
        case .moon: body + Shapes.pillow
        case .cloud: body
        }
        let points = outside.map { fit.place($0).turned(fit.tilt) }
        let left = points.map(\.x).min()!, right = points.map(\.x).max()!
        let top = points.map(\.y).min()!, bottom = points.map(\.y).max()!
        let k = min(1, window.width / (right - left), window.height / (bottom - top))
        settledSize = k
        settled = CGPoint(x: max(window.minX - left * k, min(window.maxX - right * k, fit.centre.x)),
                          y: max(window.minY - top * k, min(window.maxY - bottom * k, fit.centre.y)))
        spot = PointSpring(fit.centre)
    }

    // MARK: What happens to it

    var isGrown: Bool { age > Figure.growing }

    /// Half as big, at the window's edge, for the rest of the night.
    func park(at corner: CGPoint) {
        isParked = true
        let reach = max(fit.a, fit.b) * 1.2
        goal = (corner, min(settledSize * 0.5, 44 / reach).clamped(min(settledSize, 30 / reach), 1))
    }

    var place: CGPoint { spot.value }

    func contains(_ point: CGPoint) -> Bool {
        let at = (point - spot.value).turned(-fit.tilt) * (1 / size.value)
        return at.over(fit.a, fit.b).length < 1.12 || (isParked && point.distance(to: spot.value) < 42)
    }

    /// A finger is on it: it gives a little, at once.
    func press(_ point: CGPoint) {
        let away = (spot.value - point).turned(-fit.tilt)
        squash.velocity += 2.4
        push.x.velocity += away.unit.x * 90 / size.value
        push.y.velocity += away.unit.y * 60 / size.value
        onFeel?(.poke)
    }

    /// He poked it: its one thing again, a little differently. In the middle of it, the poke cuts in.
    func poke() {
        pokes += 1
        isHis = true
        guard let now = act else { return perform() }
        switch kind {
        case .sun:
            snore()
            actEnd = max(actEnd, min(now + 1.5, 8))
        case .moon: if now < actEnd { actEnd = now } else { perform() }
        case .cloud: if now < actEnd { actEnd = now } else { perform() }
        }
    }

    /// Its one thing, by itself.
    func performAlone() {
        guard act == nil else { return }
        isHis = false
        perform()
    }

    private func perform() {
        act = 0
        turn += 1
        snores = 0
        didLand = false
        actEnd = switch kind {
        case .sun: [3.3, 2.5, 4.2][turn % 3]
        case .moon: [2.5, 1.7, 2.1][turn % 3]
        case .cloud: [0.75, 1.05, 0.55][turn % 3]
        }
    }

    private func feel(_ feel: Feel) { if isHis { onFeel?(feel) } }

    /// What comes out of it stays in the window too.
    private func inWindow(_ local: CGPoint, _ margin: Double) -> CGPoint {
        let inside = window.insetBy(dx: margin * size.value, dy: margin * size.value)
        let at = spot.value + local.turned(fit.tilt) * size.value
        let kept = CGPoint(x: at.x.clamped(inside.minX, inside.maxX), y: at.y.clamped(inside.minY, inside.maxY))
        return (kept - spot.value).turned(-fit.tilt) * (1 / size.value)
    }

    private func snore() {
        snores += 1
        let side = snores.isMultiple(of: 2) ? 1.0 : 0.55
        let e = fit.unit
        let mouth = fit.place(CGPoint(x: 0, y: 0.44))
        puffs.append(Puff(at: PointSpring(mouth), to: inWindow(mouth + CGPoint(x: fit.a * 0.75 * side + e * 0.45, y: -fit.b * 0.3 - e * (0.75 + 0.3 * side)), 12),
                          size: e * [0.15, 0.11, 0.18][snores % 3], life: 2.6))
        feel(.snore)
    }

    private func pop() {
        let e = fit.unit
        let side = [(-0.95, -0.95), (1.0, -0.85), (0.05, -1.3), (1.25, 0.35), (-1.25, 0.3)][turn % 5]
        let from = CGPoint(x: side.0 * fit.a * 0.4, y: side.1 * fit.b * 0.4)
        let big = e * [0.34, 0.27, 0.40][turn % 3]
        let to = inWindow(CGPoint(x: side.0 * (fit.a * 0.85 + e * 0.35), y: side.1 * (fit.b * 0.85 + e * 0.35)), big * 1.3)
        var puff = Puff(at: PointSpring(from), to: to, size: big, life: 9)
        puff.at.x.velocity = (to.x - from.x) * 5
        puff.at.y.velocity = (to.y - from.y) * 5
        puffs.append(puff)
        feel(.puffed)
    }

    func step(_ dt: Double) {
        age += dt
        let g = grown(0)
        if let goal {
            spot.step(to: goal.0, frequency: 0.75, damping: 0.85, dt)
            size.step(to: goal.1, frequency: 0.75, damping: 0.9, dt)
        } else {
            spot = PointSpring(fit.centre.mixed(settled, g.clamped(0, 1)))
            size = Spring(mix(1, settledSize, g.clamped(0, 1)))
        }
        shown += ((isDim ? 0.38 : 1) - shown) * (1 - exp(-dt * 2.5))

        var capTo = 0.0, rollTo = 0.0, swellTo = 0.0
        var openTo = kind == .sun ? 0.62 : 1.0
        if let now = act {
            act = now + dt
            switch kind {
            case .sun:
                let isUnder = now < actEnd
                capTo = isUnder ? 1 : 0
                openTo = isUnder ? 0 : 0.62
                if !didLand, now > 0.3 { didLand = true; feel(.capDown) }
                if isUnder {
                    // In, and out, and a small star with every breath out.
                    swellTo = 0.075 * sin((now - 0.5) * 2 * .pi / 1.05)
                    if now > 1.0 + 1.05 * Double(snores), now < actEnd - 0.2 { snore() }
                }
                if now > actEnd + 0.9 { act = nil }
            case .moon:
                let isDown = now < actEnd
                rollTo = isDown ? 1 : 0
                openTo = isDown ? (now < 0.5 ? 0.6 : 0) : 1.45
                if !isDown, !didLand {
                    didLand = true
                    roll.velocity -= 2.5
                    squash.velocity -= 5
                    feel(.satUp)
                }
                if now > actEnd + 1.3 { act = nil }
            case .cloud:
                let isHolding = now < actEnd
                // A very big one holds less: the window is only so big.
                swellTo = isHolding ? min(0.17, 16 / max(fit.a, fit.b)) : 0
                openTo = isHolding ? 0.1 : 1.15
                if !isHolding, !didLand {
                    didLand = true
                    swell.velocity -= 1.6
                    pop()
                }
                if now > actEnd + 0.8 { act = nil }
            }
        }
        cap.step(to: capTo, frequency: capTo > 0.5 ? 1.7 : 1.1, damping: 0.6, dt)
        roll.step(to: rollTo, frequency: rollTo > 0.5 ? 0.75 : 1.9, damping: rollTo > 0.5 ? 0.85 : 0.34, dt)
        open.step(to: age > 0.75 ? openTo : 0, frequency: 2.4, damping: 0.7, dt)
        swell.step(to: swellTo, frequency: 2.2, damping: 0.6, dt)
        squash.step(to: 0, frequency: 2.6, damping: 0.28, dt)
        push.step(to: .zero, frequency: 2.4, damping: 0.4, dt)
        for index in puffs.indices {
            puffs[index].age += dt
            puffs[index].at.step(to: puffs[index].to, frequency: kind == .sun ? 0.32 : 0.8, damping: kind == .sun ? 1 : 0.7, dt)
        }
        puffs.removeAll { $0.age > $0.life }
    }

    /// 0 on his lines, 1 filled out. It starts slowly, goes a little past, and comes back.
    private func grown(_ delay: Double) -> Double {
        let t = age - delay
        return t <= 0 ? 0 : 1 - exp(-5.2 * t) * (cos(5.6 * t) + 5.2 / 5.6 * sin(5.6 * t))
    }

    // MARK: Drawn

    func draw(_ sky: GraphicsContext) {
        var context = sky
        context.opacity = shown
        context.translateBy(x: spot.value.x, y: spot.value.y)
        context.rotate(by: .radians(fit.tilt))
        context.scaleBy(x: size.value, y: size.value)
        // Lines don't get as thin as the figure gets small.
        let w = 2.4 / pow(size.value, 0.62)
        let colour = Shapes.colour(kind)
        let e = fit.unit
        let g = grown(0)
        let breath = 0.014 * sin(age * 1.5)

        func stroke(_ part: Part, _ delay: Double, move: CGPoint = .zero) -> [[CGPoint]] {
            let shape: [[CGPoint]] = switch part {
            case .body: [body]
            case .rays: Shapes.rays
            case .cap: [Shapes.cap]
            case .brim: [Shapes.brim]
            case .pillow: [Shapes.pillow]
            }
            let k = grown(delay)
            return zip(shape, starts[part]!).map { points, from in zip(points, from).map { $1.mixed(fit.place($0 + move), k) } }
        }
        func seen(_ delay: Double, _ over: Double = 0.3) -> Double { ((age - delay) / over).eased }
        func fill(_ layer: GraphicsContext, _ points: [CGPoint], _ color: Color, _ tint: Double, _ shown: Double) {
            let path = points.path(closed: true)
            layer.fill(path, with: .color(Light.night.opacity(0.82 * shown)))
            layer.fill(path, with: .color(color.opacity(tint * shown)))
        }

        // The moon's pillow stays where it is while the moon lies down on it.
        if kind == .moon {
            let dip = roll.value.clamped(-0.3, 1.2) * 0.10
            let pillow = stroke(.pillow, 0.28).map { $0.map { CGPoint(x: $0.x * (1 + dip * 0.35), y: $0.y + dip * e * 0.4) } }[0]
            fill(context, pillow, Shapes.linen, 0.20, seen(0.35))
            Light.line(context, pillow.path(closed: true), Shapes.linen.opacity(seen(0.28)), w * 0.9)
        }

        var layer = context
        layer.translateBy(x: push.value.x, y: push.value.y)
        let foot = fit.place(CGPoint(x: 0, y: kind == .cloud ? 0.82 : 1)).y
        let sx = 1 + breath + swell.value + squash.value * 0.5, sy = 1 + breath + swell.value - squash.value * 0.5
        if kind == .moon {
            // An oval lying on its side is taller or lower than it was: it rests on the pillow all the same.
            let lie = e / max(fit.a, fit.b), angle = -1.15 * roll.value * lie * lie
            let low = ((fit.a * sin(angle)) * (fit.a * sin(angle)) + (fit.b * cos(angle)) * (fit.b * cos(angle))).squareRoot()
            layer.translateBy(x: 0, y: fit.b - low + roll.value.clamped(0, 1.1) * e * 0.10)
            layer.translateBy(x: 0, y: foot)
            layer.scaleBy(x: sx, y: sy)
            layer.translateBy(x: 0, y: -foot)
            layer.rotate(by: .radians(angle))
        } else {
            layer.translateBy(x: 0, y: foot)
            layer.scaleBy(x: sx, y: sy)
            layer.translateBy(x: 0, y: -foot)
        }

        if kind == .sun {
            for (index, ray) in stroke(.rays, 0.22).enumerated() {
                let out = 1 + 0.05 * sin(age * 1.5 + Double(index) * 1.9)
                Light.line(layer, ray.map { $0 * out }.path(closed: false), colour.opacity(seen(0.24)), w)
            }
        }

        let outline = stroke(.body, 0)[0]
        fill(layer, outline, colour, kind == .sun ? 0.46 : 0.24, seen(0.12, 0.6))

        // His own lines, as he drew them, inside it. A scribble's are many, so each is fainter.
        let ink = seams.map { stars[$0.0].distance(to: stars[$0.1]) }.reduce(0, +) / (3 * (fit.a + fit.b))
        let kept = arrival == .slid ? 1 - seen(0, 0.15) : mix(1, 0.62 / max(1, ink), seen(0.1, 0.9))
        if kept > 0.01 {
            for seam in seams {
                Light.line(layer, [stars[seam.0], stars[seam.1]].path(closed: false), Light.thread.opacity(kept), w * 0.8)
            }
        }
        Light.line(layer, outline.path(closed: true), colour.opacity(arrival == .slid ? 1 : seen(0, 0.22)), w)
        for (star, end) in zip(stars, starsEnd) {
            Light.star(layer, star.mixed(end, g), size: 0.9 / pow(size.value, 0.6), glow: mix(1, 0.55, seen(0.2, 1)), shown: 1)
        }

        face(layer, e, w, seen(0.62, 0.35))

        if kind == .sun {
            let down = CGPoint(x: 0, y: 0.60 * cap.value)
            let cloth = stroke(.cap, 0.36, move: down)[0]
            let there = seen(0.36)
            fill(layer, cloth, Shapes.cloth, 0.34, there)
            Light.line(layer, cloth.path(closed: true), Shapes.cloth.opacity(there), w * 0.9)
            Light.line(layer, stroke(.brim, 0.36, move: down)[0].path(closed: false), Shapes.cloth.opacity(there), w * 2.1)
            let tip = fit.place(Shapes.tip + down) * max(grown(0.42), 0) + CGPoint(x: 0, y: -squash.value * e * 0.5)
            Light.dot(layer, tip, e * 0.15, e * 0.15, Color.white.opacity(0.9 * seen(0.6)))
        }

        for puff in puffs { draw(puff, context, w) }
    }

    private func draw(_ puff: Puff, _ context: GraphicsContext, _ w: Double) {
        let at = puff.at.value
        let there = (puff.age / 0.4).eased * ((puff.life - puff.age) / 1.1).eased
        if kind == .sun {
            let r = puff.size * (0.5 + 0.5 * (puff.age / 0.9).eased)
            let points = (0..<10).map { CGPoint(angle: Double($0) / 10 * 2 * .pi - .pi / 2 + sin(puff.age * 1.6) * 0.25) * ($0.isMultiple(of: 2) ? r : r * 0.46) + at }
            context.fill(points.path(closed: true), with: .color(Light.thread.opacity(0.9 * there)))
            Light.halo(context, at, r * 2.4, Light.thread.opacity(0.20 * there))
        } else {
            let r = puff.size * (0.35 + 0.65 * (puff.age / 0.5).eased)
            let bob = at + CGPoint(x: 0, y: sin(puff.age * 1.3) * puff.size * 0.12)
            let points = Shapes.body(.cloud).map { CGPoint(x: $0.x * r * 1.25, y: $0.y * r) + bob }
            context.fill(points.path(closed: true), with: .color(Light.night.opacity(0.82 * there)))
            context.fill(points.path(closed: true), with: .color(Shapes.colour(.cloud).opacity(0.25 * there)))
            Light.line(context, points.path(closed: true), Shapes.colour(.cloud).opacity(there), w * 0.75)
            for side in [-1.0, 1] { eye(context, bob + CGPoint(x: side * r * 0.36, y: -r * 0.02), r * 0.9, 0.9, there, w * 0.7) }
        }
    }

    // MARK: The face

    private func face(_ layer: GraphicsContext, _ e: Double, _ w: Double, _ shown: Double) {
        guard shown > 0 else { return }
        let look = open.value.clamped(0, 1.6)
        // Wide-set on a wide one, but not as wide as it is.
        func spot(_ x: Double, _ y: Double) -> CGPoint {
            let at = fit.place(CGPoint(x: x, y: y))
            return CGPoint(x: mix(at.x, x * e, 0.45), y: mix(at.y, y * e, 0.3))
        }
        switch kind {
        case .sun:
            for side in [-1.0, 1] {
                eye(layer, spot(side * 0.36, 0.02), e, look, shown, w)
                Light.dot(layer, spot(side * 0.56, 0.30), e * 0.13, e * 0.09, Color(red: 1, green: 0.55, blue: 0.40).opacity(0.45 * shown))
            }
            mouth(layer, spot(0, 0.40), e, round: cap.value.clamped(0, 1), shown, w)
        case .moon:
            for x in [-0.56, -0.02] { wide(layer, spot(x, -0.10), e, look, shown, w) }
            mouth(layer, spot(-0.26, 0.40), e * 0.8, round: 0.75, shown, w)
        case .cloud:
            for side in [-1.0, 1] {
                eye(layer, spot(side * 0.34, -0.06), e, look, shown, w)
                Light.dot(layer, spot(side * 0.54, 0.18), e * (0.11 + 0.5 * max(swell.value, 0)), e * (0.08 + 0.5 * max(swell.value, 0)),
                          Color(red: 1, green: 0.62, blue: 0.70).opacity(0.42 * shown))
            }
            mouth(layer, spot(0, 0.22), e * 0.8, round: (swell.value * 6).clamped(0, 0.6), shown, w)
        }
    }

    /// A dark edge around each stroke of the face, so it is read over any scribble.
    private func ink(_ context: GraphicsContext, _ path: Path, _ width: Double, _ shown: Double) {
        let style = { (w: Double) in StrokeStyle(lineWidth: w, lineCap: .round, lineJoin: .round) }
        context.stroke(path, with: .color(Light.night.opacity(0.75 * shown)), style: style(width + 5))
        context.stroke(path, with: .color(Color(red: 1, green: 0.97, blue: 0.90).opacity(shown)), style: style(width))
    }

    private func eye(_ context: GraphicsContext, _ at: CGPoint, _ e: Double, _ open: Double, _ shown: Double, _ w: Double) {
        if open < 0.3 {
            var lid = Path()
            lid.move(to: at + CGPoint(x: -e * 0.12, y: 0))
            lid.addQuadCurve(to: at + CGPoint(x: e * 0.12, y: 0), control: at + CGPoint(x: 0, y: e * 0.13))
            ink(context, lid, w * 1.1, shown)
        } else {
            let tall = e * 0.125 * open
            Light.dot(context, at, e * 0.085 + 3, tall + 3, Light.night.opacity(0.75 * shown))
            Light.dot(context, at, e * 0.085, tall, Color(red: 1, green: 0.97, blue: 0.90).opacity(shown))
        }
    }

    /// The moon's: round, white, and not at all sleepy.
    private func wide(_ context: GraphicsContext, _ at: CGPoint, _ e: Double, _ open: Double, _ shown: Double, _ w: Double) {
        guard open > 0.3 else { return eye(context, at, e * 1.2, 0, shown, w) }
        let r = e * 0.17 * (0.75 + 0.25 * open)
        Light.dot(context, at, r + 3, r * min(open, 1.15) + 3, Light.night.opacity(0.75 * shown))
        Light.dot(context, at, r, r * min(open, 1.15), Color.white.opacity(shown))
        Light.dot(context, at + CGPoint(x: e * 0.02, y: -e * 0.01), r * 0.45, r * 0.45 * min(open, 1), Light.night.opacity(shown))
    }

    private func mouth(_ context: GraphicsContext, _ at: CGPoint, _ e: Double, round: Double, _ shown: Double, _ w: Double) {
        var lips = Path()
        if round > 0.5 {
            let r = e * 0.08 * (0.6 + round * 0.6 + swell.value * 3)
            lips.addEllipse(in: CGRect(x: at.x - r, y: at.y - r, width: 2 * r, height: 2 * r))
        } else {
            lips.move(to: at + CGPoint(x: -e * 0.13, y: -e * 0.02))
            lips.addQuadCurve(to: at + CGPoint(x: e * 0.13, y: -e * 0.02), control: at + CGPoint(x: 0, y: e * 0.13))
        }
        ink(context, lips, w, shown)
    }
}

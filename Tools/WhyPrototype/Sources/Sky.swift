import SwiftUI

struct Star {
    let home: CGPoint
    let size: Double
    let phase: Double
    /// How far it has been pulled from its place.
    var pull = PointSpring(.zero)
    /// 0 to 1: how much of it shows, and how lit it is.
    var presence = 0.0
    var glow = 0.0
    /// Part of a figure now: the figure draws it.
    var isTaken = false
    var at: CGPoint { home + pull.value }
}

/// A line between two stars. Its middle is a string's: it is still swinging when the next star catches the finger.
struct Join {
    let from: Int
    let to: Int
    var middle: PointSpring
}

/// The stars, and the line his finger is making.
@MainActor
final class Sky {
    private(set) var stars: [Star]
    private(set) var visits: [Int] = []
    private(set) var joins: [Join] = []
    /// The loose end of the thread: his finger, or the dad's own hand when he leaves it.
    private(set) var tip: CGPoint?
    private(set) var slack = PointSpring(.zero)
    private var loose = PointSpring(.zero)
    private(set) var looseShown = 0.0
    /// A touch that only lights a star.
    var lamp: Int?
    var onCatch: ((Feel) -> Void)?
    private var time = 0.0
    /// Where a star notices a finger, and where it catches it.
    private let notices = 78.0, catches = 30.0
    /// The finger is still on this star: it has to leave before the star can catch it again.
    private var under: Set<Int> = []

    init(stars: [CGPoint], random: inout SeededRandom) {
        self.stars = stars.map { Star(home: $0, size: .random(in: 0.8...1.25, using: &random), phase: .random(in: 0...6.28, using: &random)) }
    }

    /// 16 places, well apart, off the corners where the figures go to live.
    static func places(in window: CGRect, away corners: [CGPoint], random: inout SeededRandom) -> [CGPoint] {
        var chosen: [CGPoint] = []
        let area = window.insetBy(dx: 26, dy: 20)
        while chosen.count < 16 {
            var best = CGPoint.zero, farthest = -Double.infinity
            for _ in 0..<40 {
                let at = CGPoint(x: .random(in: area.minX...area.maxX, using: &random), y: .random(in: area.minY...area.maxY, using: &random))
                let near = chosen.map { $0.distance(to: at) }.min() ?? 200
                let corner = corners.map { $0.distance(to: at) }.min() ?? 200
                let score = min(near, 130) + min(0, corner - 58) * 3
                if score > farthest { farthest = score; best = at }
            }
            chosen.append(best)
        }
        return chosen
    }

    /// How many different stars are joined.
    var count: Int { Set(visits).count }

    func nearest(to point: CGPoint, unlit: Bool = false) -> Int? {
        stars.indices.filter { !stars[$0].isTaken && (!unlit || !visits.contains($0)) }
            .min { stars[$0].home.distance(to: point) < stars[$1].home.distance(to: point) }
    }

    // MARK: The finger

    /// The nearest star answers, wherever he touches.
    func begin(at point: CGPoint) {
        if let star = nearest(to: point) {
            if visits.isEmpty { slack = PointSpring(point.mixed(stars[star].home, 0.5)) }
            join(star, from: point)
        }
        tip = point
    }

    func move(to point: CGPoint) {
        guard let last = tip else { return begin(at: point) }
        tip = point
        // A fast swipe is a few far points: every star the way between them passes is caught, in order.
        let way = point - last, long = max(way.length, 0.001)
        let passed = stars.indices.compactMap { index -> (Int, Double)? in
            guard !stars[index].isTaken else { return nil }
            let along = ((stars[index].home - last).dot(way.unit)).clamped(0, long)
            let off = stars[index].home.distance(to: last + way.unit * along)
            return off < catches ? (index, along) : nil
        }
        for (index, _) in passed.sorted(by: { $0.1 < $1.1 }) where !under.contains(index) { join(index, from: point) }
        under = under.filter { stars[$0].home.distance(to: point) < catches + 12 }
    }

    /// The thread's loose end goes back to its star.
    func lift() {
        if let tip { loose = PointSpring(tip) }
        looseShown = tip == nil ? 0 : 1
        tip = nil
        under = []
    }

    private func join(_ star: Int, from finger: CGPoint) {
        under.insert(star)
        guard let last = visits.last else {
            visits = [star]
            tug(star, to: finger)
            onCatch?(.star(first: true))
            return
        }
        guard last != star else { return }
        let known = joins.contains { ($0.from, $0.to) == (last, star) || ($0.to, $0.from) == (last, star) }
        if !known {
            var middle = slack
            middle.x.velocity *= 0.5
            middle.y.velocity *= 0.5
            joins.append(Join(from: last, to: star, middle: middle))
        }
        visits.append(star)
        tug(star, to: finger)
        tug(last, to: stars[star].home)
        slack = PointSpring(stars[star].at.mixed(finger, 0.5))
        onCatch?(known ? .again : .star(first: false))
    }

    private func tug(_ star: Int, to point: CGPoint) {
        let way = point - stars[star].at
        let push = way.unit * min(way.length * 9, 240)
        stars[star].pull.x.velocity += push.x
        stars[star].pull.y.velocity += push.y
    }

    // MARK: A line that has become something

    func take() -> (stars: [CGPoint], visits: [Int]) {
        let used = Array(Set(visits)).sorted()
        let taken = (used.map { stars[$0].at }, visits.compactMap { used.firstIndex(of: $0) })
        for star in used { stars[star].isTaken = true; stars[star].presence = 0; stars[star].glow = 0 }
        visits = []
        joins = []
        tip = nil
        looseShown = 0
        under = []
        return taken
    }

    func free() { for star in stars.indices { stars[star].isTaken = false } }

    func step(_ dt: Double, finger: CGPoint?) {
        time += dt
        for index in stars.indices {
            var star = stars[index]
            let lit = visits.contains(index) || lamp == index
            star.glow += ((lit ? 1 : 0) - star.glow) * (1 - exp(-dt * (lit ? 14 : 2.2)))
            star.presence = star.isTaken ? 0 : min(1, star.presence + dt / 1.6)
            var lean = CGPoint.zero
            if let finger, !star.isTaken {
                let way = finger - star.home, near = (1 - way.length / notices).clamped(0, 1)
                lean = way * (0.30 * near.eased)
                if !lit { star.glow = max(star.glow, 0.42 * near.eased) }
            }
            star.pull.step(to: lean, frequency: 3.4, damping: 0.42, dt)
            stars[index] = star
        }
        for index in joins.indices {
            let middle = stars[joins[index].from].at.mixed(stars[joins[index].to].at, 0.5)
            joins[index].middle.step(to: middle, frequency: 5, damping: 0.2, dt)
        }
        guard let last = visits.last else { return }
        let end = tip ?? loose.value
        // The longer it is, the less it sags.
        let length = stars[last].at.distance(to: end)
        slack.step(to: stars[last].at.mixed(end, 0.5) + CGPoint(x: 0, y: 16 * (1 - length / 190).clamped(0, 1) * (length / 40).clamped(0, 1)),
                   frequency: 4.2, damping: 0.36, dt)
        if tip == nil, looseShown > 0 {
            loose.step(to: stars[last].at, frequency: 2.6, damping: 0.8, dt)
            looseShown = max(0, looseShown - dt / 0.35)
        }
    }

    // MARK: Drawn

    func draw(_ context: GraphicsContext) {
        for join in joins {
            Light.string(context, stars[join.from].at, join.middle.value, stars[join.to].at, Light.thread, 2.2)
        }
        if let last = visits.last {
            if let tip {
                Light.string(context, stars[last].at, slack.value, tip, Light.thread, 1.8)
                Light.halo(context, tip, 46, Light.thread.opacity(0.16))
            } else if looseShown > 0 {
                Light.string(context, stars[last].at, slack.value, loose.value, Light.thread.opacity(looseShown), 1.8)
            }
        }
        for star in stars where star.presence > 0.01 {
            // It breathes, over seconds. Nothing up here blinks.
            let breath = 0.94 + 0.06 * sin(time * 0.8 + star.phase)
            Light.star(context, star.at, size: star.size, glow: star.glow, shown: star.presence.eased * breath)
        }
    }
}

/// Everything in the sky is drawn with these: a line and its glow, a dot and its halo.
enum Light {
    static let night = Color(red: 0.055, green: 0.075, blue: 0.17)
    static let thread = Color(red: 1, green: 0.91, blue: 0.70)

    static func line(_ context: GraphicsContext, _ path: Path, _ color: Color, _ width: Double) {
        func stroke(_ times: Double, _ opacity: Double) {
            context.stroke(path, with: .color(color.opacity(opacity)), style: StrokeStyle(lineWidth: width * times, lineCap: .round, lineJoin: .round))
        }
        for (times, opacity) in [(6.5, 0.035), (5, 0.045), (3.6, 0.06), (2.3, 0.10)] { stroke(times, opacity) }
        stroke(1, 0.95)
    }

    static func string(_ context: GraphicsContext, _ a: CGPoint, _ middle: CGPoint, _ b: CGPoint, _ color: Color, _ width: Double) {
        var path = Path()
        path.move(to: a)
        // Through the middle, not only towards it.
        path.addQuadCurve(to: b, control: middle * 2 - a.mixed(b, 0.5))
        line(context, path, color, width)
    }

    static func halo(_ context: GraphicsContext, _ at: CGPoint, _ radius: Double, _ color: Color) {
        let box = CGRect(x: at.x - radius, y: at.y - radius, width: 2 * radius, height: 2 * radius)
        context.fill(Path(ellipseIn: box), with: .radialGradient(Gradient(colors: [color, color.opacity(0)]), center: at, startRadius: 0, endRadius: radius))
    }

    static func dot(_ context: GraphicsContext, _ at: CGPoint, _ rx: Double, _ ry: Double, _ color: Color) {
        context.fill(Path(ellipseIn: CGRect(x: at.x - rx, y: at.y - ry, width: 2 * rx, height: 2 * ry)), with: .color(color))
    }

    static func star(_ context: GraphicsContext, _ at: CGPoint, size: Double, glow: Double, shown: Double) {
        guard shown > 0.01 else { return }
        halo(context, at, size * (11 + 15 * glow), (glow > 0.02 ? thread : .white).opacity((0.16 + 0.34 * glow) * shown))
        let r = size * (2.3 + 2.1 * glow)
        dot(context, at, r, r, Color(red: 1, green: 0.97 - 0.02 * glow, blue: 0.93 - 0.10 * glow).opacity((0.74 + 0.26 * glow) * shown))
    }
}

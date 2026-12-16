import SwiftUI

enum Kind { case sun, moon, cloud }

/// How a figure arrives.
enum Arrival: CaseIterable { case fitted, slid }

/// Where a figure's own shape goes on his lines. A figure is drawn in units: its body is the circle of radius 1, and what
/// sticks out of it, a cap or a pillow, is past 1. `place` bends that circle to the outline of his stars, so nothing ever
/// crosses itself, however odd the lines.
struct Fit {
    private(set) var centre: CGPoint
    private(set) var tilt = 0.0
    private(set) var a: Double
    private(set) var b: Double
    private var rho = [Double](repeating: 1, count: Fit.around)
    private static let around = 72

    /// The unit its face is drawn in: a wide sun has wide-set eyes, not wide eyes.
    var unit: Double { min(a, b) }
    private var past: Double { min((a * b).squareRoot(), unit * 1.5) }

    init(_ kind: Kind, _ arrival: Arrival, stars: [CGPoint]) {
        let mean = stars.reduce(.zero, +) * (1 / Double(stars.count))
        let spread = stars.map { $0 - mean }
        let xx = spread.map { $0.x * $0.x }.reduce(0, +), yy = spread.map { $0.y * $0.y }.reduce(0, +)
        let xy = spread.map { $0.x * $0.y }.reduce(0, +)

        if arrival == .fitted {
            // As tilted as they are, from the nearer of level and upright: never upside down, never on its side.
            var angle = 0.5 * atan2(2 * xy, xx - yy)
            if angle > .pi / 4 { angle -= .pi / 2 } else if angle < -.pi / 4 { angle += .pi / 2 }
            let middle = (xx + yy) / 2, off = (((xx - yy) / 2) * ((xx - yy) / 2) + xy * xy).squareRoot()
            let long = (middle + off).squareRoot(), short = max(middle - off, 0).squareRoot()
            // Round lines have no direction: no tilt for them.
            tilt = (angle * ((long - short) / max(long, 1) / 0.4).eased).clamped(-0.56, 0.56)
        }

        let angle = -tilt
        let level = spread.map { $0.turned(angle) }
        let pad = 15.0
        let left = level.map(\.x).min()! - pad, right = level.map(\.x).max()! + pad
        let top = level.map(\.y).min()! - pad, bottom = level.map(\.y).max()! + pad
        let middle = CGPoint(x: (left + right) / 2, y: (top + bottom) / 2)
        centre = mean + middle.turned(tilt)
        var a = max((right - left) / 2, 44), b = max((bottom - top) / 2, 44)
        defer { self.a = a; self.b = b }
        (self.a, self.b) = (a, b)

        guard arrival == .fitted else {
            // Only his place and his size are kept.
            let r = (a * b).squareRoot().clamped(50, 150)
            a = r
            b = r
            return
        }
        a = max(a, b / 1.75)
        b = max(b, a / 1.75)

        // Between a plain oval and the outline of his stars, rounded off.
        var outline = (0..<12).map { CGPoint(angle: Double($0) / 12 * 2 * .pi) * 0.3 }
        for star in level {
            let at = star - middle
            for step in 0..<10 { outline.append((at + CGPoint(angle: Double(step) / 10 * 2 * .pi) * pad).over(a, b)) }
        }
        let hull = outline.hull
        // The moon has a bite out of it already: it bends less.
        let bend = kind == .moon ? 0.36 : 0.58
        let raw = (0..<Fit.around).map { index -> Double in
            mix(1, hull.reach(Double(index) / Double(Fit.around) * 2 * .pi), bend).clamped(0.78, 1.32)
        }
        let rim = raw.indices.map { index in
            var sum = 0.0, weight = 0.0
            for step in -7...7 {
                let w = exp(-Double(step * step) / 12)
                sum += raw[(index + step + Fit.around) % Fit.around] * w
                weight += w
            }
            return sum / weight
        }
        rho = rim
        // All of them inside it, or as good as.
        var tight = 1.0
        for star in level {
            let at = (star - middle).over(a, b)
            tight = max(tight, min(at.length * 1.07 / edge(atan2(at.y, at.x)), 1.3))
        }
        a *= tight
        b *= tight
    }

    private func edge(_ angle: Double) -> Double {
        let turn = angle / (2 * .pi)
        let at = (turn - turn.rounded(.down)) * Double(Fit.around)
        let low = Int(at) % Fit.around
        return mix(rho[low], rho[(low + 1) % Fit.around], at - at.rounded(.down))
    }

    /// From the figure's units to points, around its centre, before it is tilted.
    func place(_ at: CGPoint) -> CGPoint {
        let k = at.length
        guard k > 0.0001 else { return .zero }
        // The middle keeps the plain oval, or a face near it would bend with the rim.
        let r = mix(1, edge(atan2(at.y, at.x)), min(k, 1).eased)
        let rim = CGPoint(x: at.x / k * a * r, y: at.y / k * b * r)
        return k <= 1 ? rim * k : rim + rim.unit * ((k - 1) * past)
    }

    func local(_ star: CGPoint) -> CGPoint { (star - centre).turned(-tilt) }
}

extension CGPoint {
    init(angle: Double) { self.init(x: cos(angle), y: sin(angle)) }
    func turned(_ angle: Double) -> CGPoint { CGPoint(x: x * cos(angle) - y * sin(angle), y: x * sin(angle) + y * cos(angle)) }
    func over(_ a: Double, _ b: Double) -> CGPoint { CGPoint(x: x / a, y: y / b) }
    func cross(_ other: CGPoint) -> Double { x * other.y - y * other.x }

    func nearest(on path: [CGPoint]) -> CGPoint {
        var best = path[0], least = distance(to: best)
        for (from, to) in zip(path, path.dropFirst()) {
            let way = to - from, long = way.length
            guard long > 0.001 else { continue }
            let at = from + way.unit * (self - from).dot(way.unit).clamped(0, long)
            if distance(to: at) < least { least = distance(to: at); best = at }
        }
        return best
    }
}

extension [CGPoint] {
    /// The points a rubber band around them would touch.
    var hull: [CGPoint] {
        let sorted = self.sorted { ($0.x, $0.y) < ($1.x, $1.y) }
        func half(_ points: [CGPoint]) -> [CGPoint] {
            var chain: [CGPoint] = []
            for point in points {
                while chain.count > 1, (chain[chain.count - 1] - chain[chain.count - 2]).cross(point - chain[chain.count - 1]) <= 0 { chain.removeLast() }
                chain.append(point)
            }
            return chain.dropLast()
        }
        return half(sorted) + half(sorted.reversed())
    }

    /// How far a closed outline around the origin reaches in a direction.
    func reach(_ angle: Double) -> Double {
        let way = CGPoint(angle: angle)
        for index in indices {
            let from = self[index], side = self[(index + 1) % count] - from
            let bottom = way.cross(side)
            guard abs(bottom) > 1e-9 else { continue }
            let far = from.cross(side) / bottom, along = from.cross(way) / bottom
            if far > 0, along >= -1e-6, along <= 1 + 1e-6 { return far }
        }
        return 1
    }

    /// A soft curve through a few points, as many points as asked between each two.
    func curved(closed: Bool, _ between: Int = 8) -> [CGPoint] {
        func at(_ index: Int) -> CGPoint { closed ? self[(index + count) % count] : self[Swift.min(Swift.max(index, 0), count - 1)] }
        var out: [CGPoint] = []
        for index in 0..<(closed ? count : count - 1) {
            let p = (at(index - 1), at(index), at(index + 1), at(index + 2))
            for step in 0..<between {
                let t = Double(step) / Double(between)
                let one = (p.2 - p.0) * (0.5 * t)
                let two = (p.0 * 2 - p.1 * 5 + p.2 * 4 - p.3) * (0.5 * t * t)
                let three = (p.1 * 3 - p.0 - p.2 * 3 + p.3) * (0.5 * t * t * t)
                out.append(p.1 + one + two + three)
            }
        }
        if !closed { out.append(self[count - 1]) }
        return out
    }

    func path(closed: Bool) -> Path {
        var path = Path()
        path.addLines(self)
        if closed { path.closeSubpath() }
        return path
    }
}

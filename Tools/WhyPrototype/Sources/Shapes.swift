import SwiftUI

/// The three figures in their own units: a body of radius 1 around zero, y down. A few strokes each.
enum Shapes {
    static func body(_ kind: Kind) -> [CGPoint] {
        switch kind {
        case .sun: return (0..<120).map { CGPoint(angle: Double($0) / 120 * 2 * .pi) }
        case .moon: return moon
        case .cloud: return cloud
        }
    }

    /// A fat crescent: a circle with a bite on the right, so there is room for a face.
    private static let moon: [CGPoint] = {
        let bite = CGPoint(x: 0.98, y: -0.42), r = 0.74
        let d = bite.length, toBite = atan2(bite.y, bite.x)
        let half = acos((1 - r * r + d * d) / (2 * d))
        let outer = (0...86).map { CGPoint(angle: toBite + half + (2 * .pi - 2 * half) * Double($0) / 86) }
        let from = outer.last! - bite, to = outer.first! - bite
        let start = atan2(from.y, from.x)
        var sweep = atan2(to.y, to.x) - start
        if sweep > 0 { sweep -= 2 * .pi }
        let inner = (1..<34).map { bite + CGPoint(angle: start + sweep * Double($0) / 34) * r }
        return outer + inner
    }()

    private static let cloud: [CGPoint] = (0..<132).map { index in
        let angle = Double(index) / 132 * 2 * .pi
        // Five bumps over the top and the sides, and almost flat below.
        let bumps = 0.88 + 0.22 * abs(sin((angle - 0.42) * 2.5 + 0.1)).squareRoot()
        let down = sin(angle)
        guard down > 0.05 else { return CGPoint(angle: angle) * bumps }
        let flat = 0.82 / down
        // A soft corner between the two.
        let r = -log(exp(-bumps * 14) + exp(-flat * 14)) / 14
        return CGPoint(angle: angle) * r
    }

    static let rays: [[CGPoint]] = (0..<11).map { index in
        let way = CGPoint(angle: (-8 + 196 * Double(index) / 10) * .pi / 180)
        return [1.15, 1.22, index.isMultiple(of: 2) ? 1.40 : 1.32].map { way * $0 }
    }

    static let cap: [CGPoint] = [
        (-0.91, -0.46), (-0.80, -0.92), (-0.40, -1.36), (0.18, -1.58), (0.80, -1.46), (1.24, -1.10), (1.42, -0.70),
        (1.12, -0.92), (0.94, -0.90), (0.91, -0.46), (0.48, -0.34), (0, -0.30), (-0.48, -0.34)
    ].map { CGPoint(x: $0.0, y: $0.1) }.curved(closed: true, 6)
    static let brim: [CGPoint] = [(-0.93, -0.46), (-0.48, -0.34), (0, -0.30), (0.48, -0.34), (0.93, -0.46)]
        .map { CGPoint(x: $0.0, y: $0.1) }.curved(closed: false)
    static let tip = CGPoint(x: 1.44, y: -0.62)

    static let pillow: [CGPoint] = [
        (-1.06, 0.86), (-0.5, 0.95), (0, 0.93), (0.5, 0.95), (1.06, 0.86), (0.99, 1.16), (1.08, 1.48),
        (0.5, 1.39), (0, 1.42), (-0.5, 1.39), (-1.08, 1.48), (-0.99, 1.16)
    ].map { CGPoint(x: $0.0, y: $0.1) }.curved(closed: true, 6)

    static func colour(_ kind: Kind) -> Color {
        switch kind {
        case .sun: Color(red: 1, green: 0.79, blue: 0.34)
        case .moon: Color(red: 0.80, green: 0.87, blue: 1)
        case .cloud: Color(red: 0.77, green: 0.74, blue: 0.93)
        }
    }

    static let cloth = Color(red: 0.56, green: 0.72, blue: 0.95)
    static let linen = Color(red: 0.95, green: 0.80, blue: 0.78)
}

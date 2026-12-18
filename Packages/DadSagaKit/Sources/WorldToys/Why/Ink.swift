import SwiftUI

/// What a shadow is made of, gathered in the wall's own units. `soft` parts run together like ink, `fine` ones stay thin, and
/// through `holes` the light comes again.
struct Ink {
    enum Part { case fill(Path), line(Path, Double) }
    /// A point of a drawing.
    typealias Dot = CGPoint

    var soft: [Part] = [], fine: [Part] = []
    var holes: [(Part, Double)] = []
    var place = CGAffineTransform.identity

    private var size: Double { abs(place.a * place.d - place.b * place.c).squareRoot() }

    private func placed(_ part: Part) -> Part {
        switch part {
        case .fill(let path): .fill(path.applying(place))
        case let .line(path, width): .line(path.applying(place), width * size)
        }
    }

    mutating func add(_ part: Part, fine isFine: Bool = false) {
        if isFine { fine.append(placed(part)) } else { soft.append(placed(part)) }
    }

    mutating func hole(_ part: Part, _ opacity: Double = 1) {
        if opacity > 0.01 { holes.append((placed(part), opacity)) }
    }

    /// Draws with the ink moved, turned about `pivot` and sized, and puts it back.
    mutating func at(_ point: CGPoint, turn: Double = 0, across: Double = 1, down: Double = 1, _ draw: (inout Ink) -> Void) {
        let before = place
        place = CGAffineTransform(translationX: point.x, y: point.y).rotated(by: turn * .pi / 180).scaledBy(x: across, y: down)
            .concatenating(place)
        draw(&self)
        place = before
    }
}

enum Form {
    static func oval(_ x: Double, _ y: Double, _ width: Double, _ height: Double, turn: Double = 0) -> Ink.Part {
        let path = Path(ellipseIn: CGRect(x: -width / 2, y: -height / 2, width: width, height: height))
        return .fill(path.applying(CGAffineTransform(translationX: x, y: y).rotated(by: turn * .pi / 180)))
    }

    /// A soft line through its points.
    static func line(_ points: [CGPoint], _ width: Double) -> Ink.Part { .line(curve(points, isClosed: false), width) }

    static func limb(_ start: CGPoint, _ end: CGPoint, _ width: Double) -> Ink.Part {
        .line(Path { $0.addLines([start, end]) }, width)
    }

    static func polygon(_ points: [CGPoint]) -> Ink.Part {
        .fill(Path {
            $0.addLines(points)
            $0.closeSubpath()
        })
    }

    static func round(_ points: [CGPoint]) -> Ink.Part { .fill(curve(points, isClosed: true)) }

    static func curve(_ points: [CGPoint], isClosed: Bool) -> Path {
        let count = points.count
        func point(_ index: Int) -> CGPoint { isClosed ? points[(index + count) % count] : points[min(count - 1, max(0, index))] }
        return Path { path in
            path.move(to: points[0])
            for index in 0..<(isClosed ? count : count - 1) {
                let before = point(index - 1), from = point(index), next = point(index + 1), after = point(index + 2)
                path.addCurve(
                    to: next, control1: CGPoint(x: from.x + (next.x - before.x) / 6, y: from.y + (next.y - before.y) / 6),
                    control2: CGPoint(x: next.x - (after.x - from.x) / 6, y: next.y - (after.y - from.y) / 6)
                )
            }
            if isClosed { path.closeSubpath() }
        }
    }
}

extension CGPoint {
    func moved(_ across: Double, _ down: Double) -> CGPoint { CGPoint(x: x + across, y: y + down) }
}

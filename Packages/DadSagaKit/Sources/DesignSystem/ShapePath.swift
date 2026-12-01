import SwiftUI

/// A shape's outline as plain `Double` maths, before SwiftUI stores it: `Path` keeps its points as `Float`, so a
/// contract records these elements, never `Path.forEach` (ADR-0093 §4). Android's `ShapePath` computes the same
/// elements in `Double` and converts them only to draw.
package enum ShapePathElement: Equatable, Sendable {
    case move(ShapePoint)
    case line(ShapePoint)
    case quad(end: ShapePoint, control: ShapePoint)
    /// Swift's order: the end point, then the two control points. Compose's `cubicTo` takes the controls first.
    case cubic(end: ShapePoint, control1: ShapePoint, control2: ShapePoint)
    case close
}

package struct ShapePoint: Equatable, Sendable {
    package var x, y: Double

    package init(x: Double, y: Double) {
        self.x = x
        self.y = y
    }
}

/// The rectangle a shape fills. `maxX` is `x + width` and `midX` is `x + width / 2`, and likewise down.
package struct ShapeRect: Equatable, Sendable {
    package var x, y, width, height: Double

    package init(x: Double, y: Double, width: Double, height: Double) {
        self.x = x
        self.y = y
        self.width = width
        self.height = height
    }

    package init(_ rect: CGRect) {
        self.init(x: rect.minX, y: rect.minY, width: rect.width, height: rect.height)
    }

    package var minX: Double { x }
    package var minY: Double { y }
    package var maxX: Double { x + width }
    package var maxY: Double { y + height }
    package var midX: Double { x + width / 2 }
    package var midY: Double { y + height / 2 }
}

extension Path {
    /// The elements drawn, as `Path` stores them.
    package init(_ elements: [ShapePathElement]) {
        self.init()
        for element in elements {
            switch element {
            case .move(let point): move(to: CGPoint(point))
            case .line(let point): addLine(to: CGPoint(point))
            case let .quad(end, control): addQuadCurve(to: CGPoint(end), control: CGPoint(control))
            case let .cubic(end, control1, control2):
                addCurve(to: CGPoint(end), control1: CGPoint(control1), control2: CGPoint(control2))
            case .close: closeSubpath()
            }
        }
    }
}

private extension CGPoint {
    init(_ point: ShapePoint) {
        self.init(x: point.x, y: point.y)
    }
}

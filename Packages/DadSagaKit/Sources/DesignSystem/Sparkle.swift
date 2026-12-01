import SwiftUI

/// A four-pointed sparkle, for celebrations and legendary items.
public struct Sparkle: Shape {
    public init() {}

    public func path(in rect: CGRect) -> Path {
        Path(Self.elements(in: ShapeRect(rect)))
    }

    /// The outline in `Double`, as the hero art's contract records it (ADR-0093 §4).
    package static func elements(in rect: ShapeRect) -> [ShapePathElement] {
        let mid = ShapePoint(x: rect.midX, y: rect.midY)
        let rad = min(rect.width, rect.height) / 2
        let pinch = rad * 0.28
        return [
            .move(ShapePoint(x: mid.x, y: mid.y - rad)),
            .quad(end: ShapePoint(x: mid.x + rad, y: mid.y), control: ShapePoint(x: mid.x + pinch, y: mid.y - pinch)),
            .quad(end: ShapePoint(x: mid.x, y: mid.y + rad), control: ShapePoint(x: mid.x + pinch, y: mid.y + pinch)),
            .quad(end: ShapePoint(x: mid.x - rad, y: mid.y), control: ShapePoint(x: mid.x - pinch, y: mid.y + pinch)),
            .quad(end: ShapePoint(x: mid.x, y: mid.y - rad), control: ShapePoint(x: mid.x - pinch, y: mid.y - pinch))
        ]
    }
}

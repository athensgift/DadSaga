import DesignSystem

/// The custom shapes' outlines in `Double`, in the rectangle they fill: what `HeroGear.swift`'s `Shape`s draw and
/// `contract/hero-art/geometry/shapes.json` records (ADR-0093 §4). `Path` stores `Float`, so it is never what is
/// recorded.
enum HeroShapePaths {
    /// The outline of a custom shape, or `nil` for the shapes SwiftUI draws itself.
    static func elements(of shape: ArtShape, in rect: ShapeRect) -> [ShapePathElement]? {
        switch shape {
        case .trapezoid(let topRatio): trapezoid(topRatio: topRatio, in: rect)
        case .shield: shield(in: rect)
        case .crestLetter: crestLetter(in: rect)
        case .mouth(let openness): mouth(openness: openness, in: rect)
        case .sparkle: Sparkle.elements(in: rect)
        case .rectangle, .roundedRectangle, .unevenRoundedRectangle, .capsule, .ellipse, .circle, .topHalfEllipse,
             .bottomHalfEllipse: nil
        }
    }

    /// A symmetric trapezoid. `topRatio` is the top edge's width relative to the bottom: 0 gives a triangle.
    static func trapezoid(topRatio: Double, in rect: ShapeRect) -> [ShapePathElement] {
        let inset = rect.width * (1 - topRatio) / 2
        return [
            .move(ShapePoint(x: rect.minX + inset, y: rect.minY)),
            .line(ShapePoint(x: rect.maxX - inset, y: rect.minY)),
            .line(ShapePoint(x: rect.maxX, y: rect.maxY)),
            .line(ShapePoint(x: rect.minX, y: rect.maxY)),
            .close
        ]
    }

    /// A crest: flat top, sides curving into a point at the bottom. The controls are at `maxY * 0.8`, not 0.8 of the
    /// way down: the same thing only in a rectangle at the origin.
    static func shield(in rect: ShapeRect) -> [ShapePathElement] {
        [
            .move(ShapePoint(x: rect.minX, y: rect.minY)),
            .line(ShapePoint(x: rect.maxX, y: rect.minY)),
            .quad(end: ShapePoint(x: rect.midX, y: rect.maxY), control: ShapePoint(x: rect.maxX, y: rect.maxY * 0.8)),
            .quad(end: ShapePoint(x: rect.minX, y: rect.minY), control: ShapePoint(x: rect.minX, y: rect.maxY * 0.8)),
            .close
        ]
    }

    /// The "D" on Super Dad's crest: a straight back and a round belly.
    static func crestLetter(in rect: ShapeRect) -> [ShapePathElement] {
        let bend = rect.minX + rect.width * 0.4
        return [
            .move(ShapePoint(x: rect.minX, y: rect.minY)),
            .line(ShapePoint(x: bend, y: rect.minY)),
            .cubic(
                end: ShapePoint(x: bend, y: rect.maxY),
                control1: ShapePoint(x: rect.maxX + rect.width * 0.15, y: rect.minY),
                control2: ShapePoint(x: rect.maxX + rect.width * 0.15, y: rect.maxY)
            ),
            .line(ShapePoint(x: rect.minX, y: rect.maxY)),
            .close
        ]
    }

    /// The mouth as one shape, so it can morph: a thin smile at `openness` 0, a wide open grin at 1.
    static func mouth(openness: Double, in rect: ShapeRect) -> [ShapePathElement] {
        let upperDip = 4 * (1 - openness)
        let lowerDip = 8 + 9 * openness
        return [
            .move(ShapePoint(x: rect.minX, y: rect.minY)),
            .quad(end: ShapePoint(x: rect.maxX, y: rect.minY), control: ShapePoint(x: rect.midX, y: rect.minY + upperDip)),
            .quad(end: ShapePoint(x: rect.minX, y: rect.minY), control: ShapePoint(x: rect.midX, y: rect.minY + lowerDip)),
            .close
        ]
    }
}

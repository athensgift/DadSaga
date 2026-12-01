import Foundation

// The dad as a description (ADR-0093): a tree of shapes in the figure's design units, y down, that pure builders make
// and `ArtView` draws. `ContractHeroArtTests` records it for Android, which draws the same tree.

/// A point or a distance in design units, y down.
struct ArtVector: Equatable, Sendable {
    var x, y: Double

    static let zero = ArtVector(x: 0, y: 0)
}

struct ArtSize: Equatable, Sendable {
    var width, height: Double
}

/// Positive degrees turn clockwise on screen, about `pivot`, measured from the node's centre.
struct ArtRotation: Equatable, Sendable {
    var degrees: Double
    var pivot: ArtVector = .zero
}

/// A scale about `pivot`, measured from the node's centre.
struct ArtScale: Equatable, Sendable {
    var x, y: Double
    var pivot: ArtVector = .zero
}

/// What a leaf draws, filling its frame. The custom shapes are `HeroGear.swift`'s and DesignSystem's `Sparkle`.
enum ArtShape: Equatable, Sendable {
    case rectangle
    case roundedRectangle(cornerRadius: Double)
    case unevenRoundedRectangle(topLeading: Double, bottomLeading: Double, bottomTrailing: Double, topTrailing: Double)
    case capsule, ellipse
    /// Inscribed in the shorter side, centred.
    case circle
    /// The arc of the ellipse between two fractions of a turn, from its rightmost point clockwise on screen: SwiftUI's
    /// `Ellipse().trim(from:to:)`. Filled, its chord closes it (the top half, `0.5` to `1`, is a dome); stroked, it is
    /// open. A gradient spans the whole ellipse's frame. Fractions other than quarter turns only on a square frame,
    /// where an arc by angle and a trim along the outline agree.
    case ellipseArc(start: Double, end: Double)
    case trapezoid(topRatio: Double)
    case shield, crestLetter
    case mouth(openness: Double)
    case sparkle
}

struct ArtStroke: Equatable, Sendable {
    enum Cap: String, Sendable { case butt, round, square }
    enum Join: String, Sendable { case miter, round, bevel }

    var width: Double
    var cap: Cap = .butt
    var join: Join = .miter
    var dash: [Double] = []
}

/// One colour, or a vertical gradient over the leaf's frame, top then bottom.
enum ArtFill: Equatable, Sendable {
    case color(ArtColor)
    case gradient(top: ArtColor, bottom: ArtColor)
}

/// A stroke is centred on the outline; a strokeBorder lies inside it on the shapes that can be inset (the rectangles,
/// the capsule, the ellipse and the circle), and is drawn as a stroke on the others.
enum ArtPaint: Equatable, Sendable {
    case fill(ArtFill)
    case stroke(ArtColor, ArtStroke)
    case strokeBorder(ArtColor, ArtStroke)

    static func solid(_ color: ArtColor) -> ArtPaint { .fill(.color(color)) }
    static func gradient(_ top: ArtColor, _ bottom: ArtColor) -> ArtPaint { .fill(.gradient(top: top, bottom: bottom)) }
}

/// A leaf's clip: a rectangle in its frame (origin at the frame's top left), or a shape filling the frame.
enum ArtClip: Equatable, Sendable {
    case rect(x: Double, y: Double, width: Double, height: Double)
    case shape(ArtShape)
}

/// Applied to the node drawn as one layer, in order.
enum ArtEffect: Equatable, Sendable {
    /// Four hard shadows, +width and −width horizontally, then vertically: a cartoon outline.
    case outline(width: Double, color: ArtColor)
    /// One soft shadow.
    case glow(color: ArtColor, radius: Double)
}

/// A node of the drawing. Its centre sits at its parent's centre plus `offset`; it is scaled, then rotated, then
/// offset. Opacity and clip are on leaves only. `part` is unique among siblings: `ArtView` keys children by it.
struct ArtNode: Equatable, Sendable {
    enum Content: Equatable, Sendable {
        case shape(ArtShape, size: ArtSize, paint: ArtPaint)
        case symbol(String, pointSize: Double, color: ArtColor)
        /// The wardrobe's block letters only: black, rounded.
        case text(String, pointSize: Double, color: ArtColor)
        case group([ArtNode])
    }

    var part: String
    var content: Content
    var scale: ArtScale?
    var rotation: ArtRotation?
    var offset: ArtVector = .zero
    /// Leaves only.
    var opacity: Double = 1
    /// Leaves only.
    var clip: ArtClip?
    var effects: [ArtEffect] = []

    var children: [ArtNode] {
        if case .group(let children) = content { children } else { [] }
    }
}

extension ArtNode {
    /// A leaf shape of `width` × `height`, centred at (`x`, `y`) from its parent's centre.
    static func shape(
        _ part: String, _ shape: ArtShape, _ width: Double, _ height: Double, _ paint: ArtPaint,
        x: Double = 0, y: Double = 0, rotation: ArtRotation? = nil, scale: ArtScale? = nil, opacity: Double = 1,
        clip: ArtClip? = nil, effects: [ArtEffect] = []
    ) -> ArtNode {
        ArtNode(
            part: part, content: .shape(shape, size: ArtSize(width: width, height: height), paint: paint),
            scale: scale, rotation: rotation, offset: ArtVector(x: x, y: y), opacity: opacity, clip: clip,
            effects: effects
        )
    }

    /// Children drawn back to front, centred at (`x`, `y`) from the parent's centre.
    static func group(
        _ part: String, _ children: [ArtNode], x: Double = 0, y: Double = 0, rotation: ArtRotation? = nil,
        scale: ArtScale? = nil, effects: [ArtEffect] = []
    ) -> ArtNode {
        ArtNode(
            part: part, content: .group(children), scale: scale, rotation: rotation, offset: ArtVector(x: x, y: y),
            effects: effects
        )
    }

    /// The same node, moved by (`x`, `y`) and renamed.
    func placed(_ part: String, x: Double = 0, y: Double = 0) -> ArtNode {
        var node = self
        node.part = part
        node.offset = ArtVector(x: x, y: y)
        return node
    }
}

extension ArtRotation {
    /// `degrees` about the point (`x`, `y`) from the node's centre.
    static func degrees(_ degrees: Double, x: Double = 0, y: Double = 0) -> ArtRotation {
        ArtRotation(degrees: degrees, pivot: ArtVector(x: x, y: y))
    }
}

import Foundation

/// The hair the dad chose for a child, the same for every gender (ADR-0131 §7). Parts are placed from the head's centre,
/// in shares of its radius, so a style keeps its form as the child grows.
struct ChildHair {
    let style: ChildFeatures.Hair
    let stage: ChildAvatar.Stage
    let radius: Double
    let color: ArtColor
    /// The parting of braids.
    let scalp: ArtColor
    let sway: Double

    private static let sides: [(name: String, side: Double)] = [("left", -1), ("right", 1)]

    // MARK: Behind the head

    /// Back to front; empty when the style has nothing behind the head.
    var behind: [ArtNode] {
        switch style {
        case .little, .short, .curly: []
        case .afro: afro
        case .long:
            // Round over the head, then straight down to the shoulders.
            [
                .shape("back.top", .circle, radius * 2 + 8, radius * 2 + 8, .solid(color)),
                .shape("back", .roundedRectangle(cornerRadius: radius * 0.35), radius * 2 + 8, radius * 1.15,
                       .solid(color), y: radius * 0.55)
            ]
        case .ponytail: ponytail
        // A toddler's are the two buns on top.
        case .pigtails: stage == .toddler ? [] : pigtails
        case .braids: braids
        }
    }

    private var afro: [ArtNode] {
        let puffs = stride(from: 170.0, through: 370, by: 25).map { degrees in
            let angle = degrees * .pi / 180
            return ArtVector(x: radius * 1.02 * cos(angle), y: radius * (-0.32 + 1.0 * sin(angle)))
        }
        return [.shape("afro", .circle, radius * 2.2, radius * 2.2, .solid(color), y: -radius * 0.32)]
            + puffs.enumerated().map { index, puff in
                .shape("afro.\(index)", .circle, radius * 0.62, radius * 0.62, .solid(color), x: puff.x, y: puff.y)
            }
    }

    /// Like the dad's: tied at the back, falling to one side.
    private var ponytail: [ArtNode] {
        [
            .shape("tail.top", .ellipse, radius * 1.1, radius * 0.75, .solid(color), x: radius * 0.8, y: -radius * 0.78,
                   rotation: .degrees(42)),
            .shape("tail", .ellipse, radius * 0.6, radius * 1.75, .solid(color), x: radius * 1.14, y: radius * 0.06,
                   rotation: .degrees(-9 + sway, y: -radius * 0.8))
        ]
    }

    private var pigtails: [ArtNode] {
        Self.sides.map { name, side in
            .shape("pigtail.\(name)", .ellipse, radius * 0.58, radius * 1.3, .solid(color), x: side * (radius + 2),
                   y: radius * 0.1, rotation: .degrees(-side * 22 + sway, y: -radius * 0.6))
        }
    }

    /// One a side, in links that narrow to the tip, with a light line where the strands cross.
    private var braids: [ArtNode] {
        let width = radius * 0.4, length = radius * 1.45
        let top = -radius * 0.3
        return Self.sides.flatMap { name, side -> [ArtNode] in
            let turn = -side * 8 + sway * 0.5
            let links = 4
            let step = (length - width) / Double(links - 1)
            return (0..<links).flatMap { link -> [ArtNode] in
                let down = width / 2 + Double(link) * step
                let place = ArtVector(x: side * (radius + 1), y: top + down)
                let size = width * (1.12 - Double(link) * 0.08)
                let body = ArtNode.shape("braid.\(name).\(link)", .ellipse, size, step * 1.5, .solid(color),
                                         x: place.x, y: place.y, rotation: .degrees(turn, y: -down))
                guard link < links - 1 else { return [body] }
                let crossing = down + step / 2
                return [body, .shape("crossing.\(name).\(link)", .capsule, size * 0.75, 1.1,
                                     .solid(.ink(.highlight, 0.25)), x: place.x, y: top + crossing,
                                     rotation: .degrees(turn, y: -crossing))]
            }
        }
    }

    // MARK: On the head

    /// Over the head, back to front.
    var onTop: [ArtNode] {
        switch style {
        case .little: little
        case .short: short
        case .curly: curls
        case .afro: [Self.cap(radius: radius, depth: 0.55, color: color)]
        case .long, .ponytail: [Self.cap(radius: radius, depth: 0.8, color: color)]
        case .pigtails: [Self.cap(radius: radius, depth: stage == .toddler ? 0.6 : 0.8, color: color)]
            + (stage == .toddler ? Self.buns(radius: radius, color: color) : [])
        case .braids: [
            Self.cap(radius: radius, depth: 0.7, color: color),
            .shape("parting", .capsule, 1.3, radius * 0.6, .solid(scalp), y: -radius * 0.72)
        ]
        }
    }

    /// A baby's curl, over the faintest shadow once he stands.
    private var little: [ArtNode] {
        let curl = Self.curl(radius: radius, color: color)
        guard stage != .baby else { return [curl] }
        var shadow = color
        shadow.opacity = 0.15
        return [.shape("shadow", .circle, radius * 2, radius * 2, .solid(shadow),
                       clip: .rect(x: 0, y: 0, width: radius * 2, height: radius * 0.6)), curl]
    }

    /// Today's hair of a boy, at every age.
    private var short: [ArtNode] {
        switch stage {
        case .baby, .toddler: Self.tufted(radius: radius, color: color)
        case .preschooler, .kid: Self.fringed(radius: radius, stage: stage, color: color)
        }
    }

    private var curls: [ArtNode] {
        // Along the top of the head, then one by each temple.
        let places = [200.0, 226, 248, 270, 292, 314, 340].map { degrees in
            let angle = degrees * .pi / 180
            return ArtVector(x: radius * 0.9 * cos(angle), y: radius * 0.86 * sin(angle))
        }
        return [Self.cap(radius: radius, depth: 0.1, color: color)] + places.enumerated().map { index, place in
            .shape("curl.\(index)", .circle, radius * 0.6, radius * 0.6, .solid(color), x: place.x, y: place.y)
        }
    }

    // MARK: Pieces 1.0's hair shares

    static func curl(radius: Double, color: ArtColor) -> ArtNode {
        .shape("curl", .ellipseArc(start: 0.1, end: 0.8), 8, 8, .stroke(color, ArtStroke(width: 2.5, cap: .round)),
               y: -radius + 1)
    }

    static func tufted(radius: Double, color: ArtColor) -> [ArtNode] {
        [cap(radius: radius, depth: 0.6, color: color)] + [-5.0, 0, 5].enumerated().map { index, x in
            .shape("tuft.\(index)", .capsule, 4, 8, .solid(color), x: x, y: -radius - 2, rotation: .degrees(x * 3))
        }
    }

    static func fringed(radius: Double, stage: ChildAvatar.Stage, color: ArtColor) -> [ArtNode] {
        [
            cap(radius: radius, depth: stage == .kid ? 0.9 : 0.75, color: color),
            .shape("fringe", .capsule, radius * 1.1, 7, .solid(color), x: -3, y: -radius * 0.62, rotation: .degrees(-12))
        ]
    }

    static func buns(radius: Double, color: ArtColor) -> [ArtNode] {
        sides.map { name, side in
            .shape("bun.\(name)", .circle, 11, 11, .solid(color), x: side * (radius + 2), y: -radius * 0.6)
        }
    }

    /// Hair covering the top of the head; `depth` is how far down the sides it reaches (0...1 of the radius). It was a
    /// circle masked by a rectangle aligned to its top.
    static func cap(radius: Double, depth: Double, color: ArtColor) -> ArtNode {
        let side = radius * 2 + 3
        return .shape("cap", .circle, side, side, .solid(color),
                      clip: .rect(x: 0, y: 0, width: side, height: radius * (0.55 + depth * 0.45)))
    }
}

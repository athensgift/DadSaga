/// A child's hair, the same for every gender (ADR-0131 §7). Parts are placed from the head's centre,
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
        // Around the mass from one ear over the top to the other, in shares of the radius.
        let puffs: [(x: Double, y: Double)] = [
            (-1.005, -0.146), (-0.985, -0.579), (-0.781, -0.963), (-0.431, -1.226), (0, -1.32), (0.431, -1.226),
            (0.781, -0.963), (0.985, -0.579), (1.005, -0.146)
        ]
        return [.shape("afro", .circle, radius * 2.2, radius * 2.2, .solid(color), y: -radius * 0.32)]
            + puffs.enumerated().map { index, puff in
                .shape("afro.\(index)", .circle, radius * 0.62, radius * 0.62, .solid(color), x: radius * puff.x,
                       y: radius * puff.y)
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
        case .afro: [cap(depth: 0.55)]
        case .long, .ponytail: [cap(depth: stage == .kid ? 0.9 : 0.8)]
        case .pigtails: [cap(depth: stage == .toddler ? 0.6 : 0.8)]
            + (stage == .toddler ? buns : [])
        case .braids: [
            cap(depth: 0.7),
            .shape("parting", .capsule, 1.3, radius * 0.6, .solid(scalp), y: -radius * 0.72)
        ]
        }
    }

    /// A baby's curl, over the faintest shadow once he stands.
    private var little: [ArtNode] {
        guard stage != .baby else { return [curl] }
        var shadow = color
        shadow.opacity = 0.15
        return [.shape("shadow", .circle, radius * 2, radius * 2, .solid(shadow),
                       clip: .rect(x: 0, y: 0, width: radius * 2, height: radius * 0.6)), curl]
    }

    /// Three tufts on the youngest, a fringe from the preschooler on.
    private var short: [ArtNode] {
        switch stage {
        case .baby, .toddler:
            [cap(depth: 0.6)] + [-5.0, 0, 5].enumerated().map { index, x in
                .shape("tuft.\(index)", .capsule, 4, 8, .solid(color), x: x, y: -radius - 2, rotation: .degrees(x * 3))
            }
        case .preschooler, .kid:
            [
                cap(depth: stage == .kid ? 0.9 : 0.75),
                .shape("fringe", .capsule, radius * 1.1, 7, .solid(color), x: -3, y: -radius * 0.62,
                       rotation: .degrees(-12))
            ]
        }
    }

    private var curls: [ArtNode] {
        // Over the top of the head from temple to temple, in shares of the radius.
        let places: [(x: Double, y: Double)] = [
            (-0.846, -0.294), (-0.625, -0.619), (-0.337, -0.797), (0, -0.86), (0.337, -0.797), (0.625, -0.619),
            (0.846, -0.294)
        ]
        return [cap(depth: 0.1)] + places.enumerated().map { index, place in
            .shape("curl.\(index)", .circle, radius * 0.6, radius * 0.6, .solid(color), x: radius * place.x,
                   y: radius * place.y)
        }
    }

    // MARK: Pieces

    private var curl: ArtNode {
        .shape("curl", .ellipseArc(start: 0.1, end: 0.8), 8, 8, .stroke(color, ArtStroke(width: 2.5, cap: .round)),
               y: -radius + 1)
    }

    private var buns: [ArtNode] {
        Self.sides.map { name, side in
            .shape("bun.\(name)", .circle, 11, 11, .solid(color), x: side * (radius + 2), y: -radius * 0.6)
        }
    }

    /// Hair covering the top of the head; `depth` is how far down the sides it reaches (0...1 of the radius). It was a
    /// circle masked by a rectangle aligned to its top.
    private func cap(depth: Double) -> ArtNode {
        let side = radius * 2 + 3
        return .shape("cap", .circle, side, side, .solid(color),
                      clip: .rect(x: 0, y: 0, width: side, height: radius * (0.55 + depth * 0.45)))
    }
}

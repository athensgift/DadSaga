import Foundation

// The dad's hair (ADR-0044, ADR-0131 §7): each style free, and under a hat. Short, curly, long and shaved are drawn
// alike in both, since every hat covers what rises above it.

/// A thin line of hair: where its centre is, and how far it leans, clockwise.
struct HairStrand {
    let x, y, tilt: Double

    init(_ x: Double, _ y: Double, _ tilt: Double) {
        self.x = x
        self.y = y
        self.tilt = tilt
    }
}

private struct Braid {
    let name: String
    /// -1 for the braid on the left of the drawing, 1 on the right.
    let side: Double
    let x, tilt: Double
    let isOuter: Bool
}

extension HeroFigureArt {
    /// Everything of the hair behind the head, back to front: the edge of the hair on top, so that its line never
    /// crosses the face, then the hair itself, then what closes the gap at the temples.
    static func hairBehind(_ features: HeroFeatures, skin: AvatarSkin, hatEdge: Double?) -> [ArtNode] {
        let tones = features.hairColor.tones
        let onTop = hairOnTop(features, skin: skin, hatEdge: hatEdge)?.children ?? []
        let hair = [tones.hair, tones.temple].map { ArtPaint.solid(.hair($0)) }
        let edges = silhouettes(onTop.filter { node in
            guard case let .shape(_, _, paint) = node.content else { return false }
            return hair.contains(paint)
        }, tones.edge)
        return (edges.isEmpty ? [] : [.group("hair.edge", edges)]) + hairMass(features, hatEdge: hatEdge)
            + underHair(features, hatEdge: hatEdge)
    }

    private static func hairMass(_ features: HeroFeatures, hatEdge: Double?) -> [ArtNode] {
        let tones = features.hairColor.tones
        let hatEdge = room(under: hatEdge, tones)
        switch features.hair {
        case .long:
            // Down to the jaw on both sides of the face, so it shows under every hat.
            return edged([
                .shape("hair.back", .roundedRectangle(cornerRadius: 12), 48, 36,
                       .gradient(.hair(tones.hair), .hair(tones.hair, 0.9)), y: -28)
            ], tones.edge) +
                strands(tones.hairStrand, "hair.back", [HairStrand(-22, -22, 4), HairStrand(22, -22, -4)], length: 13)
        case .afro: return afro(tones, hatEdge: hatEdge)
        case .braids: return braids(tones, hatEdge: hatEdge)
        case .bun: return bun(tones, hatEdge: hatEdge)
        case .ponytail: return ponytail(tones, hatEdge: hatEdge)
        case .short, .sidePart, .curly, .shaved, .thinning, .turban: return []
        }
    }

    /// Hair over the face's top edge; `nil` when none shows.
    static func hairOnTop(_ features: HeroFeatures, skin: AvatarSkin, hatEdge: Double?) -> ArtNode? {
        let tones = features.hairColor.tones
        let hatEdge = room(under: hatEdge, tones)
        switch features.hair {
        case .short, .long: return .group("hair", domeAndSideburns(tones))
        case .curly: return .group("hair", curls(tones))
        case .shaved: return .group("hair", shavedHead(tones))
        case .thinning: return .group("hair", thinning(tones, hatEdge: hatEdge))
        case .afro: return hatEdge == nil ? .group("hair", [dome(tones, height: 24)]) : nil
        case .braids: return hatEdge == nil ? .group("hair", braidedTop(tones, skin: skin)) : nil
        case .bun, .ponytail: return .group("hair", pulledBack(tones, hatEdge: hatEdge))
        case .sidePart: return .group("hair", sidePart(tones, skin: skin, hatEdge: hatEdge))
        case .turban: return nil
        }
    }

    // MARK: Styles

    private static func domeAndSideburns(_ tones: HairTones) -> [ArtNode] {
        [
            dome(tones, height: 26),
            .shape("sideburn.left", .capsule, 5, 11, .solid(.hair(tones.temple)), x: -19, y: -34),
            .shape("sideburn.right", .capsule, 5, 11, .solid(.hair(tones.temple)), x: 19, y: -34)
        ] + crownStrands(tones)
    }

    private static func curls(_ tones: HairTones) -> [ArtNode] {
        // Where the curls sit along the top of the head.
        let curls: [(x: Double, y: Double)] = [(-15, -37), (-7.5, -41.5), (0, -43), (7.5, -41.5), (15, -37)]
        return curls.enumerated().map { index, curl in
            .shape("curl.\(index)", .circle, 14, 14, .solid(.hair(tones.hair)), x: curl.x, y: curl.y)
        } + [
            .shape("curl.left", .circle, 7, 7, .solid(.hair(tones.temple)), x: -19.5, y: -32),
            .shape("curl.right", .circle, 7, 7, .solid(.hair(tones.temple)), x: 19.5, y: -32)
        ] + crownStrands(tones)
    }

    /// No hair to speak of: a faint shadow of it and a highlight on the scalp. The shadow is the top of the head
    /// itself, so it never stands out above the scalp.
    private static func shavedHead(_ tones: HairTones) -> [ArtNode] {
        [scalpShadow("shadow", tones, height: 10, opacity: 0.22), scalpShine()]
    }

    /// Short hair at the sides, following the head down to the ears, and a bare top with the faintest shadow.
    private static func thinning(_ tones: HairTones, hatEdge: Double?) -> [ArtNode] {
        // The rim of a circle just larger than the face, which is 40 wide and centred at y -24.
        let size = 42.0
        let top = hatEdge ?? -39.5
        func side(_ part: String, x: Double) -> ArtNode {
            .shape(part, .circle, size, size, .solid(.hair(tones.temple)), y: -24,
                   clip: .rect(x: x, y: top + 24 + size / 2, width: 5, height: -28 - top))
        }
        let sides = [side("side.left", x: 0), side("side.right", x: size - 5)]
        guard hatEdge == nil else { return sides }
        return [scalpShadow("shadow", tones, height: 8.5, opacity: 0.15), scalpShine()] + sides
    }

    /// A round mass around the head, or what a hat leaves of it at both sides.
    private static func afro(_ tones: HairTones, hatEdge: Double?) -> [ArtNode] {
        func puffs(_ points: [(x: Double, y: Double)], size: Double) -> [ArtNode] {
            points.enumerated().map { index, point in
                .shape("afro.\(index)", .circle, size, size, .solid(.hair(tones.hair)), x: point.x, y: point.y)
            }
        }
        if let hatEdge {
            return edged(puffs([-21, 21].flatMap { side in
                [(side, hatEdge + 7.5), (side * 1.05, hatEdge + 15)]
            }, size: 15), tones.edge) + strands(
                tones.hairStrand, "afro", [HairStrand(-24, hatEdge + 11, 10), HairStrand(24, hatEdge + 11, -10)], length: 7
            )
        }
        return edged([.shape("afro", .circle, 42, 42, .solid(.hair(tones.hair)), y: -34)] + puffs([
            (-17.5, -27), (-18.5, -36), (-14.5, -44), (-8, -49), (0, -50.5), (8, -49), (14.5, -44), (18.5, -36),
            (17.5, -27)
        ], size: 11.5), tones.edge) + strands(
            tones.hairStrand, "afro", [
                HairStrand(-20, -36, 10), HairStrand(-13, -47, 40), HairStrand(0, -51.5, 90), HairStrand(13, -47, -40),
                HairStrand(20, -36, -10)
            ], length: 6
        )
    }

    /// The top the braids fall from, with the rows between them in the scalp's colour.
    private static func braidedTop(_ tones: HairTones, skin: AvatarSkin) -> [ArtNode] {
        let rows = [HairStrand(-12, -43, 30), HairStrand(-4, -45, 10), HairStrand(4, -45, -10), HairStrand(12, -43, -30)]
        return [dome(tones, height: 24)] + rows.enumerated().map { index, row in
            .shape("row.\(index)", .capsule, 1.2, 9, .solid(.skin(skin, .shade)), x: row.x, y: row.y,
                   rotation: .degrees(row.tilt))
        }
    }

    /// Two braids a side, down to the jaw, fanning out from under the hair on top or the hat's edge.
    private static func braids(_ tones: HairTones, hatEdge: Double?) -> [ArtNode] {
        let top = hatEdge.map { $0 + 0.5 } ?? -41
        let bottom = -8.0
        let columns = [
            Braid(name: "left.back", side: -1, x: 19.5, tilt: 14, isOuter: true),
            Braid(name: "right.back", side: 1, x: 19.5, tilt: 14, isOuter: true),
            Braid(name: "left.front", side: -1, x: 17.5, tilt: 4, isOuter: false),
            Braid(name: "right.front", side: 1, x: 17.5, tilt: 4, isOuter: false)
        ]
        // Light on dark hair, dark on white: where the strands cross.
        let crossing = tones.edge.map { ArtColor.hair($0) } ?? .ink(.highlight, 0.22)
        return columns.flatMap { column in
            let length = bottom - top - (column.isOuter ? 4 : 0)
            let tilt = -column.side * column.tilt
            return edged([
                .shape("braid.\(column.name)", .capsule, 5.8, length,
                       .solid(.hair(column.isOuter ? tones.temple : tones.hair)), x: column.side * column.x,
                       y: top + length / 2, rotation: .degrees(tilt, y: -length / 2))
            ], tones.edge) + (1...Int((length - 6.5) / 4.5)).map { index in
                let down = Double(index) * 4.5 + 2.5
                return .shape("crossing.\(column.name).\(index)", .capsule, 5, 1, .solid(crossing),
                              x: column.side * column.x, y: top + down,
                              // About the braid's top, like the braid.
                              rotation: .degrees(tilt, y: -down))
            }
        }
    }

    /// On top, or tied at the nape when a hat is in the way.
    private static func bun(_ tones: HairTones, hatEdge: Double?) -> [ArtNode] {
        let place = hatEdge == nil ? ArtVector(x: 0, y: -50) : ArtVector(x: 22.5, y: -12.5)
        let sweep = hatEdge.map { [sweptBack(tones, hatEdge: $0)] } ?? []
        return edged(sweep + [
            .shape("bun", .circle, 12, 12, .solid(.hair(tones.hair)), x: place.x, y: place.y)
        ], tones.edge) + strands(tones.hairStrand, "bun", [HairStrand(place.x + 2, place.y - 2, 50)], length: 6)
    }

    /// Tied at the back and falling to one side, since the dad is only seen from the front: from the crown down to the
    /// shoulder, or from the nape when a hat is in the way.
    private static func ponytail(_ tones: HairTones, hatEdge: Double?) -> [ArtNode] {
        let hair = ArtPaint.solid(.hair(tones.hair))
        if let hatEdge {
            return edged([
                sweptBack(tones, hatEdge: hatEdge),
                .shape("tail", .ellipse, 10, 21, hair, x: 23.5, y: -13, rotation: .degrees(-20))
            ], tones.edge) + strands(tones.hairStrand, "tail", [HairStrand(25, -12, -20)], length: 11)
        }
        return edged([
            .shape("tail.top", .ellipse, 19, 13, hair, x: 16.5, y: -44, rotation: .degrees(38)),
            .shape("tail", .ellipse, 11, 33, hair, x: 24.5, y: -25.5, rotation: .degrees(-7))
        ], tones.edge) + strands(
            tones.hairStrand, "tail", [HairStrand(25, -30, -7), HairStrand(27, -19, -7)], length: 11
        )
    }

    /// From under the hat, around the ear, to where the hair is tied: what joins the bun or the tail to the head.
    private static func sweptBack(_ tones: HairTones, hatEdge: Double) -> ArtNode {
        let height = -11 - hatEdge
        return .shape("swept", .ellipse, 16, height, .solid(.hair(tones.hair)), x: 18.5, y: hatEdge + height / 2)
    }

    /// Flat on the head, for the bun or the ponytail behind it.
    private static func pulledBack(_ tones: HairTones, hatEdge: Double?) -> [ArtNode] {
        let y = hatEdge.map { $0 + 4 } ?? -35
        let sides: [ArtNode] = [
            .shape("sideburn.left", .capsule, 4, 8, .solid(.hair(tones.temple)), x: -19, y: y),
            .shape("sideburn.right", .capsule, 4, 8, .solid(.hair(tones.temple)), x: 19, y: y)
        ]
        guard hatEdge == nil else { return sides }
        return [dome(tones, height: 20)] + sides + crownStrands(tones)
    }

    private static func sidePart(_ tones: HairTones, skin: AvatarSkin, hatEdge: Double?) -> [ArtNode] {
        guard hatEdge == nil else { return domeAndSideburns(tones) }
        return [
            dome(tones, height: 26),
            .shape("sideburn.left", .capsule, 5, 11, .solid(.hair(tones.temple)), x: -19, y: -34),
            .shape("sideburn.right", .capsule, 5, 11, .solid(.hair(tones.temple)), x: 19, y: -34),
            .shape("sweep", .ellipse, 29, 12, .solid(.hair(tones.hair)), x: 5, y: -45, rotation: .degrees(13))
        ] + crownStrands(tones) + [
            .shape("part", .capsule, 1.6, 10, .solid(.skin(skin, .shade)), x: -9.5, y: -44.5, rotation: .degrees(16))
        ]
    }

    // MARK: Pieces

    /// How far the silhouette of `edged` reaches past the hair.
    private static let edgeWidth = 0.8

    /// Where hair may start under a hat: its edge, or lower by the width of the hair's own.
    private static func room(under hatEdge: Double?, _ tones: HairTones) -> Double? {
        hatEdge.map { tones.edge == nil ? $0 : $0 + edgeWidth }
    }

    /// Between the hair and the curve of the head, at the temples, where the background would show through.
    private static func underHair(_ features: HeroFeatures, hatEdge: Double?) -> [ArtNode] {
        let tones = features.hairColor.tones
        let top: Double
        switch features.hair {
        case .short, .sidePart: top = -40
        case .braids, .bun, .ponytail: top = room(under: hatEdge, tones) ?? -40
        case .afro, .curly, .long, .shaved, .thinning, .turban: return []
        }
        let height = -31.5 - top
        return [.shape("hair.under", .rectangle, 39, height, .solid(.hair(tones.temple)), y: top + height / 2)]
    }

    private static func dome(_ tones: HairTones, height: Double) -> ArtNode {
        .shape("dome", .ellipseArc(start: 0.5, end: 1), 42, height, .solid(.hair(tones.hair)), y: -39)
    }

    private static func scalpShadow(_ part: String, _ tones: HairTones, height: Double, opacity: Double) -> ArtNode {
        .shape(part, .circle, 40, 40, .solid(.hair(tones.shadow, opacity)), y: -24,
               clip: .rect(x: 0, y: 0, width: 40, height: height))
    }

    private static func scalpShine() -> ArtNode {
        .shape("shine", .capsule, 10, 3, .solid(.ink(.highlight, 0.45)), x: -7, y: -41, rotation: .degrees(-18))
    }

    private static func crownStrands(_ tones: HairTones) -> [ArtNode] {
        strands(tones.hairStrand, "hair", [
            HairStrand(-12, -42, 35), HairStrand(-4, -44.5, 12), HairStrand(5, -44.5, -14), HairStrand(13, -42, -36)
        ], length: 7)
    }

    /// Thin lines of a second tone; none when the colour has one tone.
    static func strands(
        _ tone: HairTone?, _ part: String, _ places: [HairStrand], length: Double,
        width: Double = 1.5
    ) -> [ArtNode] {
        guard let tone else { return [] }
        return places.enumerated().map { index, place in
            .shape("\(part).strand.\(index)", .capsule, width, length, .solid(.hair(tone)), x: place.x, y: place.y,
                   rotation: .degrees(place.tilt))
        }
    }

    /// The shapes over one silhouette of `edge`, `edgeWidth` larger all around; the shapes alone when the colour needs none.
    static func edged(_ shapes: [ArtNode], _ edge: HairTone?) -> [ArtNode] {
        silhouettes(shapes, edge) + shapes
    }

    /// The silhouette alone, for when something is drawn between it and the shapes.
    static func silhouettes(_ shapes: [ArtNode], _ edge: HairTone?) -> [ArtNode] {
        guard let edge else { return [] }
        return shapes.compactMap { node in
            guard case let .shape(shape, size, _) = node.content else { return nil }
            var silhouette = node
            silhouette.part = "\(node.part).edge"
            var grown = ArtSize(width: size.width + 2 * edgeWidth, height: size.height + 2 * edgeWidth)
            if case .ellipseArc = shape {
                // Half of an ellipse: its flat side is at the frame's centre, so it moves down by the edge's width.
                grown.height += 2 * edgeWidth
                silhouette.offset.y += edgeWidth
            }
            if case let .rect(x, y, width, height)? = node.clip {
                silhouette.clip = .rect(x: x, y: y, width: width + 2 * edgeWidth, height: height + 2 * edgeWidth)
            }
            silhouette.content = .shape(shape, size: grown, paint: .solid(.hair(edge)))
            return silhouette
        }
    }
}

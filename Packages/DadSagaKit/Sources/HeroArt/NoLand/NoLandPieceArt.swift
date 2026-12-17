import DesignSystem

/// What they wear for the rain (ADR-0143). No cord, string, strap or hood on anything: coats close with poppers.
public enum NoLandBoots: CaseIterable, Hashable, Sendable { case stripes, spots, frogs }

public enum NoLandCoat: CaseIterable, Hashable, Sendable { case plain, spots, stripes }

public enum NoLandPiece: Hashable, Sendable {
    case boots(NoLandBoots)
    /// One of the chosen, in his hand, for the foot it holds out.
    case boot(NoLandBoots, isFirst: Bool)
    case woollyHat, rainHat, bucket
}

/// The pieces by themselves, each with its middle at zero, in the figures' units.
enum NoLandPieceArt {
    static func piece(_ piece: NoLandPiece) -> ArtNode {
        switch piece {
        case .boots(let boots): pair(boots)
        case let .boot(boots, isFirst): .group("boots", [boot(boots, toe: isFirst ? -1 : 1)], y: 8)
        case .woollyHat: woollyHat
        case .rainHat: rainHat
        case .bucket: uprightBucket
        }
    }

    private static let edge = ArtPaint.strokeBorder(.ink(.ink, 0.28), ArtStroke(width: 1))

    // MARK: Boots

    /// Side by side as they should be: the toes a little towards each other.
    static func pair(_ boots: NoLandBoots) -> ArtNode {
        .group("boots", [
            placed(boot(boots, toe: 1), "left", x: -12), placed(boot(boots, toe: -1), "right", x: 12)
        ], y: 8)
    }

    private static func placed(_ node: ArtNode, _ part: String, x: Double) -> ArtNode { node.placed(part, x: x) }

    /// One boot, standing on zero. `toe`: which way it points, -1 left, 1 right. On its own foot it points a little in, and
    /// on the other one it points out.
    static func boot(_ boots: NoLandBoots, toe: Double) -> ArtNode {
        let look: (base: ArtColor, shade: ArtColor) = switch boots {
        case .stripes: (.ink(.gold), .ink(.orange))
        case .spots: (.ink(.orange), .ink(.capeShade))
        case .frogs: (.ink(.green), .ink(.greenShade))
        }
        let base = ArtPaint.solid(look.base), shade = ArtPaint.solid(look.shade)
        var parts: [ArtNode] = [
            .shape("shaft", .roundedRectangle(cornerRadius: 3), 12, 15, base, y: -10),
            .shape("shaftEdge", .roundedRectangle(cornerRadius: 3), 12, 15, edge, y: -10),
            .shape("toe", .capsule, 17, 9.5, base, x: toe * 4, y: -4.8),
            .shape("toeEdge", .capsule, 17, 9.5, edge, x: toe * 4, y: -4.8),
            .shape("sole", .capsule, 17, 2.6, shade, x: toe * 4, y: -1.2),
            .shape("top", .capsule, 13.5, 3.6, shade, y: -16.5)
        ]
        switch boots {
        case .stripes:
            parts += [-12.2, -8.2].enumerated().map { index, height in
                .shape("stripe.\(index)", .rectangle, 11.4, 1.9, .solid(.ink(.highlight, 0.9)), y: height)
            }
        case .spots:
            parts += [(-2.6, -12.4), (2.8, -9.4), (-1.6, -6.4), (toe * 8, -5.4)].enumerated().map { index, place in
                .shape("spot.\(index)", .circle, 2.9, 2.9, .solid(.ink(.highlight, 0.92)), x: place.0, y: place.1)
            }
        case .frogs:
            parts += [-1.0, 1].flatMap { side -> [ArtNode] in
                let name = side < 0 ? "left" : "right", x = toe * 8 + side * 2.9
                return [
                    .shape("eye.\(name)", .circle, 4.8, 4.8, .solid(.ink(.highlight)), x: x, y: -9.4),
                    .shape("pupil.\(name)", .circle, 2.3, 2.3, .solid(.ink(.ink)), x: x, y: -9.2)
                ]
            }
        }
        return .group("boot", parts)
    }

    // MARK: Hats

    static let woollyHat = ArtNode.group("woollyHat", [
        .shape("dome", .ellipseArc(start: 0.5, end: 1), 27, 34, .solid(.ink(.orange)), y: 8),
        .shape("stripe", .capsule, 23, 3.6, .solid(.ink(.highlight, 0.85)), y: -1.5),
        .shape("cuff", .roundedRectangle(cornerRadius: 3), 30, 8, .solid(.ink(.capeShade)), y: 7.5),
        .shape("cuffEdge", .roundedRectangle(cornerRadius: 3), 30, 8, edge, y: 7.5)
    ] + [-9.0, -3, 3, 9].enumerated().map { index, x in
        .shape("rib.\(index)", .capsule, 1.2, 6, .solid(.ink(.highlight, 0.4)), x: x, y: 7.5)
    } + pompom(y: -11))

    /// What is left of the hat for the last picture too.
    static func pompom(y: Double) -> [ArtNode] {
        [
            .shape("pompom", .circle, 10, 10, .solid(.ink(.highlight)), y: y),
            .shape("pompomEdge", .circle, 10, 10, edge, y: y)
        ]
    }

    /// A fisherman's, with a wide brim and nothing to tie it.
    static let rainHat = ArtNode.group("rainHat", [
        .shape("brim", .ellipse, 40, 11, .solid(.ink(.gold)), y: 7),
        .shape("brimEdge", .ellipse, 40, 11, edge, y: 7),
        .shape("dome", .ellipseArc(start: 0.5, end: 1), 25, 30, .solid(.ink(.gold)), y: 7),
        .shape("band", .capsule, 25, 3.4, .solid(.ink(.orange)), y: 4.5)
    ])

    // MARK: The bucket

    /// Small and light, for the beach, upside down: its rim is at the bottom, at zero. Its handle hangs behind.
    static func bucket(width: Double) -> ArtNode {
        let height = width * 0.78
        return .group("bucket", bucketSide(width: width, height: height) + [star(y: -height * 0.5, width: width)])
    }

    /// With its opening up, as it stands among the beach things.
    private static let uprightBucket: ArtNode = {
        let width = 23.0, height = width * 0.78
        return .group("bucket", [
            .shape("handle", .ellipseArc(start: 0.5, end: 1), width * 0.98, width * 1.05,
                   .stroke(.ink(.highlight), ArtStroke(width: 2.2, cap: .round)), y: -height / 2),
            .group("upright", bucketSide(width: width, height: height), y: -height / 2, rotation: .degrees(180)),
            star(y: 0, width: width)
        ])
    }()

    private static func bucketSide(width: Double, height: Double) -> [ArtNode] {
        [
            .shape("side", .trapezoid(topRatio: 0.72), width, height, .gradient(.ink(.teal), .ink(.tealShade)), y: -height / 2),
            .shape("bottom", .capsule, width * 0.72, 3, .solid(.ink(.tealShade)), y: -height),
            .shape("shine", .capsule, width * 0.08, height * 0.5, .solid(.ink(.highlight, 0.45)), x: -width * 0.3,
                   y: -height * 0.5, rotation: .degrees(8)),
            .shape("rim", .capsule, width * 1.1, width * 0.17, .solid(.ink(.teal)), y: -1),
            .shape("rimEdge", .capsule, width * 1.1, width * 0.17, edge, y: -1)
        ]
    }

    private static func star(y: Double, width: Double) -> ArtNode {
        ArtNode(part: "star", content: .symbol("star.fill", pointSize: width * 0.36, color: .ink(.gold)),
                offset: ArtVector(x: 0, y: y))
    }

    // MARK: The coat

    static func coatColors(_ coat: NoLandCoat) -> (base: ArtColor, shade: ArtColor) {
        switch coat {
        case .plain: (.ink(.gold), .ink(.orange))
        case .spots: (.ink(.orange), .ink(.capeShade))
        case .stripes: (.ink(.green), .ink(.greenShade))
        }
    }

    /// The coat's body, `size` large with its middle at zero: three poppers down the front, the top one under the chin.
    static func coat(_ coat: NoLandCoat, size: ArtSize) -> ArtNode {
        let look = coatColors(coat), half = size.height / 2
        var parts: [ArtNode] = [
            .shape("skirt", .trapezoid(topRatio: 0.8), size.width + 7, size.height * 0.55, .solid(look.base), y: half * 0.45),
            .shape("body", .roundedRectangle(cornerRadius: 9), size.width, size.height * 0.92, .solid(look.base), y: -1)
        ]
        switch coat {
        case .plain: break
        case .spots:
            let places = [(-0.32, -0.5), (0.3, -0.36), (-0.36, 0.12), (0.34, 0.24), (-0.22, 0.72), (0.26, 0.78)]
            parts += places.enumerated().map { index, place in
                .shape("spot.\(index)", .circle, 4.4, 4.4, .solid(.ink(.highlight, 0.9)), x: place.0 * size.width,
                       y: place.1 * half)
            }
        case .stripes:
            parts += [-0.45, 0.05, 0.55].enumerated().map { index, place in
                .shape("stripe.\(index)", .rectangle, size.width - 1 + 5 * max(0, place), 2.6, .solid(.ink(.highlight, 0.75)),
                       y: place * half)
            }
        }
        parts += [
            .shape("hem", .capsule, size.width + 7, 2.8, .solid(look.shade), y: half * 0.98),
            .shape("flap", .rectangle, 1.3, size.height * 0.86, .solid(look.shade), x: 3.4)
        ]
        parts += [-0.52, 0.02, 0.56].enumerated().map { index, place in
            .shape("popper.\(index)", .circle, 3.2, 3.2, .solid(.ink(.highlight)), y: place * half)
        }
        return .group("coat", parts)
    }
}

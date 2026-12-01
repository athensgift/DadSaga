import Foundation

/// One item drawn centred on its own small canvas (design units, like the figure's). The same drawing serves the
/// avatar, simplified and outlined, and the wardrobe icon, with extra detail.
enum HeroItemArt {
    /// The canvas every item fits in, so icons line up.
    static let canvas = CGSize(width: 24, height: 24)

    /// The wardrobe's icon: detailed, with the steam at its fullest and a legendary item's glow part way.
    static func icon(_ item: HeroItem) -> ArtNode {
        worn(item, glow: 1, outline: 0.45, sparkleAt: ArtVector(x: 10, y: -10), detailed: true, tierGlow: 0.6)
    }

    /// The steam, then the outlined item with its tier's glow, then a legendary item's sparkle.
    static func worn(
        _ item: HeroItem, glow: Double, outline: Double, sparkleAt sparkle: ArtVector, detailed: Bool = false,
        tierGlow: Double? = nil
    ) -> ArtNode {
        let tierGlow = tierGlow ?? glow
        var art = self.item(item, detailed: detailed)
        art.part = "art"
        art.effects = [.outline(width: outline, color: .ink(.ink, 0.75))]
        var parts = [steam(item, glow: glow)].compactMap { $0 }
        guard item.tier == .legendary else { return .group("worn", parts + [art]) }
        art.effects.append(.glow(color: .ink(.gold, 0.45 + 0.45 * tierGlow), radius: 2.5 + 2 * tierGlow))
        parts.append(art)
        parts.append(.shape(
            "sparkle", .sparkle, 5, 5, .solid(.ink(.gold)), x: sparkle.x, y: sparkle.y,
            scale: ArtScale(x: 0.75 + 0.35 * tierGlow, y: 0.75 + 0.35 * tierGlow)
        ))
        return .group("worn", parts)
    }

    /// The item alone. `detailed` adds the small details that only read at icon size: stitching, letters, buckles,
    /// highlights.
    static func item(_ item: HeroItem, detailed: Bool) -> ArtNode {
        switch item {
        case .burpCloth, .burpClothGold: burpCloth(isGold: item == .burpClothGold, detailed: detailed)
        case .mug: mug(detailed: detailed)
        case .thermos: thermos(detailed: detailed)
        case .duck: duck(detailed: detailed)
        case .blocks: blocks(detailed: detailed)
        case .diaperBag, .megaBag: bag(isMega: item == .megaBag, detailed: detailed)
        }
    }

    /// Steam over hot drinks, drawn apart from the item so the outline doesn't turn it into solid bars.
    static func steam(_ item: HeroItem, glow: Double) -> ArtNode? {
        switch item {
        case .mug: steam(offsets: [-2.5, 2.5], top: -11, opacity: 0.3 + 0.3 * glow)
        case .thermos: steam(offsets: [-1.5, 1.5], top: -16, opacity: 0.35 * glow)
        default: nil
        }
    }

    private static func steam(offsets: [Double], top: Double, opacity: Double) -> ArtNode {
        .group("steam", zip(["left", "right"], offsets).map { name, side in
            .shape("puff.\(name)", .capsule, 1.5, 5, .solid(.textSecondary(opacity)), x: side, y: top)
        })
    }

    private static let ink = ArtColor.ink(.ink, 0.45)

    private static func burpCloth(isGold: Bool, detailed: Bool) -> ArtNode {
        let trim: ArtColor = isGold ? .ink(.gold) : .ink(.blue, 0.6)
        var parts: [ArtNode] = []
        if isGold {
            // Fringe on both ends: the legendary cloth has a different outline, not just a different colour.
            for (name, side) in [("left", -1.0), ("right", 1.0)] {
                for (index, row) in [-2.6, 0, 2.6].enumerated() {
                    parts.append(.shape("fringe.\(name).\(index)", .capsule, 3, 1.3, .solid(.ink(.gold)),
                                        x: side * 9, y: row))
                }
            }
        }
        parts += [
            .shape("cloth", .roundedRectangle(cornerRadius: 3), 15, 9, .solid(.ink(.highlight))),
            // Was a `VStack(spacing: 2)` of two 1.5-high stripes, padded by 2 on each side of the 15-wide cloth.
            .shape("stripe.top", .capsule, 11, 1.5, .solid(trim), y: -1.75),
            .shape("stripe.bottom", .capsule, 11, 1.5, .solid(trim), y: 1.75)
        ]
        if detailed {
            parts.append(.shape("stitching", .roundedRectangle(cornerRadius: 2), 12.6, 6.6,
                                .strokeBorder(.ink(.chefShade), ArtStroke(width: 0.5, dash: [1, 1]))))
        }
        parts.append(.shape("edge", .roundedRectangle(cornerRadius: 3), 15, 9,
                            .strokeBorder(isGold ? .ink(.gold) : .ink(.chefShade), ArtStroke(width: 1))))
        return .group(isGold ? "burpClothGold" : "burpCloth", parts)
    }

    private static func mug(detailed: Bool) -> ArtNode {
        var parts: [ArtNode] = [
            .shape("handle", .circle, 7, 7, .stroke(.ink(.chefShade), ArtStroke(width: 2.4)), x: 6.5),
            .shape("cup", .roundedRectangle(cornerRadius: 2.5), 13, 14, .gradient(.ink(.highlight), .ink(.chefShade))),
            .shape("cup.edge", .roundedRectangle(cornerRadius: 2.5), 13, 14, .strokeBorder(ink, ArtStroke(width: 0.8))),
            .shape("band", .capsule, 13, 3, .solid(.ink(.teal)), y: 1)
        ]
        if detailed {
            parts.append(.shape("coffee", .ellipse, 10, 2, .solid(.ink(.wood)), y: -6))
            parts.append(.shape("shine", .capsule, 1.4, 6, .solid(.ink(.highlight)), x: -4, y: 1))
        }
        return .group("mug", parts)
    }

    /// Tall and narrow with a cup-lid on top: a different silhouette from the mug it replaces.
    private static func thermos(detailed: Bool) -> ArtNode {
        var parts: [ArtNode] = [
            .shape("body", .roundedRectangle(cornerRadius: 2.5), 9, 19, .gradient(.ink(.steel), .ink(.steelShade)), y: 1),
            .shape("body.edge", .roundedRectangle(cornerRadius: 2.5), 9, 19, .strokeBorder(ink, ArtStroke(width: 0.8)),
                   y: 1),
            .shape("lid", .roundedRectangle(cornerRadius: 1.5), 10, 4, .solid(.ink(.gold)), y: -9),
            .shape("cap", .roundedRectangle(cornerRadius: 1), 6, 2.5, .solid(.ink(.steelShade)), y: -12),
            .shape("band", .capsule, 9, 1.6, .solid(.ink(.gold)), y: 6)
        ]
        if detailed {
            parts.append(.shape("shine", .capsule, 1.4, 11, .solid(.ink(.highlight, 0.8)), x: -2.5, y: 0))
            parts.append(.shape("band.upper", .capsule, 9, 1.2, .solid(.ink(.gold)), y: 3))
        }
        return .group("thermos", parts)
    }

    private static func duck(detailed: Bool) -> ArtNode {
        var parts: [ArtNode] = [
            .shape("body", .ellipse, 14, 9, .solid(.ink(.gold))),
            .shape("head", .circle, 8, 8, .solid(.ink(.gold)), x: 5, y: -5),
            .shape("beak", .capsule, 4, 2, .solid(.ink(.orange)), x: 10, y: -4.5),
            .shape("eye", .circle, 1.5, 1.5, .solid(.ink(.ink)), x: 6, y: -6)
        ]
        if detailed {
            parts.append(.shape("wing", .ellipse, 7, 4, .solid(.ink(.capeShade, 0.25)), x: -1.5, y: 0.5))
            parts.append(.shape("eye.shine", .circle, 0.6, 0.6, .solid(.ink(.highlight)), x: 6.3, y: -6.3))
        }
        return .group("duck", parts, x: -1.5, y: 2)
    }

    private static func blocks(detailed: Bool) -> ArtNode {
        .group("blocks", [
            block(.orange, letter: "A", detailed: detailed).placed("block.a", x: -4.5, y: 4.5),
            block(.blue, letter: "B", detailed: detailed).placed("block.b", x: 4.5, y: 4.5),
            block(.gold, letter: "C", detailed: detailed).placed("block.c", x: 0, y: -4)
        ])
    }

    private static func block(_ color: HeroInk, letter: String, detailed: Bool) -> ArtNode {
        var parts: [ArtNode] = [
            .shape("face", .roundedRectangle(cornerRadius: 1.5), 8, 8, .solid(.ink(color))),
            .shape("edge", .roundedRectangle(cornerRadius: 1.5), 8, 8, .strokeBorder(.ink(.ink, 0.2), ArtStroke(width: 0.8)))
        ]
        if detailed {
            parts.append(ArtNode(part: "letter", content: .text(letter, pointSize: 5.5, color: .ink(.highlight))))
        }
        return .group("block", parts)
    }

    private static func bag(isMega: Bool, detailed: Bool) -> ArtNode {
        let size = isMega ? ArtSize(width: 22, height: 18) : ArtSize(width: 18, height: 15)
        let flapHeight: Double = isMega ? 8 : 7
        var parts: [ArtNode] = []
        if isMega {
            // A bottle sticking out of the side pocket: the big bag carries more, and it shows.
            parts.append(.group("bottle", [
                .shape("bottle", .roundedRectangle(cornerRadius: 1.5), 4.5, 9, .solid(.ink(.highlight))),
                .shape("bottle.edge", .roundedRectangle(cornerRadius: 1.5), 4.5, 9, .strokeBorder(ink, ArtStroke(width: 0.6))),
                // Was an `overlay(alignment: .top)` offset by -1.5: the 2-high cap's centre 3.5 above the 9-high
                // bottle's, then 1.5 more.
                .shape("cap", .capsule, 3, 2, .solid(.ink(.teal)), y: -5)
            ], x: -10, y: -6))
        }
        var flap: [ArtNode] = [
            .shape("flap", .unevenRoundedRectangle(topLeading: 4, bottomLeading: 3, bottomTrailing: 3, topTrailing: 4),
                   size.width, flapHeight, .solid(.ink(.navyShade)))
        ]
        if detailed {
            flap.append(.shape(
                "stitching", .unevenRoundedRectangle(topLeading: 3, bottomLeading: 2, bottomTrailing: 2, topTrailing: 3),
                size.width - 2, flapHeight - 2,
                .strokeBorder(.ink(.steel, 0.6), ArtStroke(width: 0.4, dash: [0.8, 0.8]))
            ))
        }
        // Was the flap's `overlay(alignment: .bottom)` offset by 1: the 2.5-high clasp's centre 1.25 above the flap's
        // bottom, then 1 lower.
        flap.append(.shape("clasp", .capsule, isMega ? 7 : 5, 2.5, .solid(isMega ? .ink(.gold) : .ink(.steel)),
                           y: isMega ? 3.75 : 3.25))
        parts.append(.shape("bag", .roundedRectangle(cornerRadius: 4), size.width, size.height,
                            .gradient(.ink(.cloth), .ink(.navyShade))))
        // Was the bag's `overlay(alignment: .top)`: the flap's centre half its height below the bag's top.
        parts.append(.group("flap", flap, y: isMega ? -5 : -4))
        if isMega {
            // Was an `overlay(alignment: .bottom)` padded by 2.5 below: the 5-high pocket's centre 5 above the
            // 18-high bag's bottom.
            parts.append(.shape("pocket", .roundedRectangle(cornerRadius: 2), 11, 5, .solid(.ink(.teal)), y: 4))
        }
        parts.append(.shape("edge", .roundedRectangle(cornerRadius: 4), size.width, size.height,
                            .strokeBorder(isMega ? .ink(.gold) : ink, ArtStroke(width: isMega ? 1.2 : 0.8))))
        return .group(isMega ? "megaBag" : "diaperBag", parts)
    }
}

import Foundation

// The torso, dressed for each dad archetype.

extension HeroFigureArt {
    /// The neck, then the outfit, which breathes about its centre.
    static func torso(style: HeroAvatar.Style, breath: Double, skin: AvatarSkin) -> ArtNode {
        let outfit: [ArtNode] = switch style {
        case .hero: superSuit(style)
        case .cool: hoodie(style)
        case .strong: tankTop(style, skin: skin)
        case .smart: vestAndTie(style)
        case .chef: chefJacket(style)
        case .fixer: overalls(style)
        }
        return .group("torso", [
            .shape("neck", .rectangle, 12, 8, .solid(.skin(skin, .shade)), y: -6),
            .group("outfit", outfit, scale: ArtScale(x: breath, y: breath))
        ])
    }

    /// An original crest (a gold shield with "D" for Dad), not any existing superhero's logo (ADR-0033). The letter
    /// is drawn, not text: a letter would be read and measured as text although it is part of the art.
    private static func superSuit(_ style: HeroAvatar.Style) -> [ArtNode] {
        [
            base(style),
            .group("crest", [
                .shape("shield", .shield, 21, 21, .gradient(.ink(.gold), .ink(.orange))),
                .shape("shield.edge", .shield, 21, 21, .stroke(.ink(.highlight), ArtStroke(width: 1.5))),
                .shape("letter", .crestLetter, 7, 8,
                       .stroke(.ink(.highlight), ArtStroke(width: 2.2, cap: .round, join: .round)), y: -1.5)
            ], y: 8),
            .shape("belt", .capsule, 40, 5, .solid(.ink(.gold)), y: 25)
        ]
    }

    private static func hoodie(_ style: HeroAvatar.Style) -> [ArtNode] {
        [
            base(style),
            .shape("pocket", .roundedRectangle(cornerRadius: 4), 24, 9, .solid(.ink(.purpleShade)), y: 23),
            .shape("hood", .ellipse, 34, 12, .solid(.ink(.purpleShade)), y: -2),
            .shape("string.left", .capsule, 1.5, 11, .solid(.ink(.highlight)), x: -4, y: 7),
            .shape("string.right", .capsule, 1.5, 11, .solid(.ink(.highlight)), x: 4, y: 7),
            // Headphones resting around the neck.
            .shape("headphones", .ellipseArc(start: 0, end: 0.5), 30, 12, .stroke(.ink(.ink), ArtStroke(width: 3)), y: -4),
            .shape("earcup.left", .roundedRectangle(cornerRadius: 3), 7, 10, .solid(.ink(.ink)), x: -15, y: -3),
            .shape("earcup.right", .roundedRectangle(cornerRadius: 3), 7, 10, .solid(.ink(.ink)), x: 15, y: -3)
        ]
    }

    private static func tankTop(_ style: HeroAvatar.Style, skin: AvatarSkin) -> [ArtNode] {
        [
            .shape("chest", .roundedRectangle(cornerRadius: 14), 46, 40, .gradient(.skin(skin, .base), .skin(skin, .shade)),
                   y: 14),
            .shape("tank", .trapezoid(topRatio: 0.5), 42, 37, style.fabric, y: 15.5,
                   clip: .shape(.roundedRectangle(cornerRadius: 8))),
            ArtNode(part: "bolt", content: .symbol("bolt.fill", pointSize: 11, color: .ink(.gold)),
                    offset: ArtVector(x: 0, y: 14))
        ]
    }

    private static func vestAndTie(_ style: HeroAvatar.Style) -> [ArtNode] {
        [
            base(style),
            .shape("shirt", .trapezoid(topRatio: 0), 18, 20, .solid(.ink(.chef)), y: 4, rotation: .degrees(180)),
            .shape("tie", .capsule, 4.5, 15, .solid(.ink(.orange)), y: 5),
            .shape("knot", .circle, 6, 6, .solid(.ink(.capeShade)), y: -3),
            .shape("button.0", .circle, 2.8, 2.8, .solid(.ink(.gold)), y: 19),
            .shape("button.1", .circle, 2.8, 2.8, .solid(.ink(.gold)), y: 26),
            .shape("pocket", .roundedRectangle(cornerRadius: 1), 8, 7, .solid(.ink(.greenShade)), x: 12, y: 12),
            .shape("pen", .capsule, 2, 8, .solid(.ink(.blue)), x: 12, y: 8)
        ]
    }

    private static func chefJacket(_ style: HeroAvatar.Style) -> [ArtNode] {
        let buttons: [ArtNode] = [("left", -6.0), ("right", 6.0)].flatMap { name, side in
            [8.0, 16.0, 24.0].enumerated().map { index, height in
                .shape("button.\(name).\(index)", .circle, 2.8, 2.8, .solid(.ink(.cloth)), x: side, y: height)
            }
        }
        return [
            base(style),
            .shape("seam", .roundedRectangle(cornerRadius: 13), 40, 40, .stroke(.ink(.chefShade), ArtStroke(width: 1)),
                   y: 14)
        ] + buttons + [
            .shape("scarf", .trapezoid(topRatio: 0), 18, 11, .gradient(.ink(.orange), .ink(.capeShade)), y: -0.5,
                   rotation: .degrees(180))
        ]
    }

    private static func overalls(_ style: HeroAvatar.Style) -> [ArtNode] {
        let straps: [ArtNode] = [("left", -9.0), ("right", 9.0)].flatMap { name, side in
            [
                .shape("strap.\(name)", .capsule, 5, 18, .solid(.ink(.blue)), x: side, y: 2),
                .shape("buckle.\(name)", .circle, 3.5, 3.5, .solid(.ink(.gold)), x: side, y: 9)
            ]
        }
        return [base(style)] + straps + [
            .shape("bib", .roundedRectangle(cornerRadius: 4), 30, 25, .gradient(.ink(.blue), .ink(.navyShade)), y: 21.5),
            .shape("pocket", .roundedRectangle(cornerRadius: 2), 13, 8, .solid(.ink(.navyShade)), y: 16),
            .shape("belt", .rectangle, 40, 5, .solid(.ink(.leather)), y: 29),
            .shape("pouch", .roundedRectangle(cornerRadius: 2), 9, 10, .solid(.ink(.wood)), x: -13, y: 32)
        ]
    }

    private static func base(_ style: HeroAvatar.Style) -> ArtNode {
        .shape("garment", .roundedRectangle(cornerRadius: 13), 40, 40, style.fabric, y: 14)
    }
}

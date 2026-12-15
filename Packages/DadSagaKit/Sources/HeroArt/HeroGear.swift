import DesignSystem
import SwiftUI

// What makes each dad recognisable: what he wears on his head, on his back and holds in his hand.

extension HeroFigureArt {
    /// What he wears on his head, back to front. A turban takes the place of his hero's hat or band, and leaves Cool
    /// Dad's shades and Smart Dad's bulb (ADR-0131 §7).
    static func headgear(style: HeroAvatar.Style, pose: HeroPose, features: HeroFeatures) -> [ArtNode] {
        let hasTurban = features.hair == .turban
        let turban = hasTurban ? [turban(style.tintInk)] : []
        switch style {
        case .hero:
            let strand = features.hairColor.tones.hairStrand.map { tone in
                ArtNode.shape("quiff.strand", .capsule, 11, 1.6, .solid(.hair(tone)), x: 5, y: -52,
                              rotation: quiffTilt(sway: pose.sway))
            }
            return turban + quiff(features, sway: pose.sway).flatMap { [$0, strand].compactMap { $0 } }
        case .cool:
            let shades = style.wornGlasses(features.glasses) == .shades ? shades(glow: pose.glow) : []
            let cap = (hasTurban ? [] : capParts()) + shades
            return turban + (cap.isEmpty ? [] : [.group("cap", cap)])
        case .strong: return hasTurban ? turban : [headband(sway: pose.sway)]
        case .smart: return turban + [idea(glow: pose.glow, rise: hasTurban ? turbanRise : 0)]
        case .chef: return hasTurban ? turban : [toque(sway: pose.sway)]
        case .fixer: return hasTurban ? turban : [hardHat()]
        }
    }

    /// Over short, curly and long hair alone.
    private static func quiff(_ features: HeroFeatures, sway: Double) -> [ArtNode] {
        guard [.short, .curly, .long].contains(features.hair) else { return [] }
        return [.shape("quiff", .ellipse, 20, 11, .solid(.hair(features.hairColor.tones.hair)), x: 5, y: -51,
                       rotation: quiffTilt(sway: sway))]
    }

    private static func quiffTilt(sway: Double) -> ArtRotation { .degrees(-18 + sway * 0.5) }

    /// Super Dad's quiff has its edge behind the head, like the rest of his hair: no line where it meets the hair.
    static func quiffEdge(style: HeroAvatar.Style, pose: HeroPose, features: HeroFeatures) -> [ArtNode] {
        guard style == .hero else { return [] }
        return silhouettes(quiff(features, sway: pose.sway), features.hairColor.tones.edge)
    }

    private static func capParts() -> [ArtNode] {
        [
            .shape("dome", .ellipseArc(start: 0.5, end: 1), 45, 30, .gradient(.ink(.purple), .ink(.purpleShade)), y: -40),
            .shape("brim", .capsule, 46, 4, .solid(.ink(.purpleShade)), y: -40),
            .shape("button", .circle, 4, 4, .solid(.ink(.highlight)), y: -54)
        ]
    }

    private static func shades(glow: Double) -> [ArtNode] {
        let lenses: [ArtNode] = [("left", -8.0), ("right", 8.0)].map { name, side in
            .group("lens.\(name)", [
                .shape("lens", .roundedRectangle(cornerRadius: 3.5), 13, 10, .solid(.ink(.ink))),
                // Was the lens's `overlay(alignment: .topLeading)`: the 5 × 1.5 glint's centre at (-4, -4.25) from
                // the 13 × 10 lens's, then offset by (2, 3).
                .shape("glint", .capsule, 5, 1.5, .solid(.ink(.highlight, 0.35 + 0.3 * glow)), x: -2, y: -1.25,
                       rotation: .degrees(-30))
            ], x: side, y: -28)
        }
        return lenses + [.shape("bridge", .rectangle, 6, 2, .solid(.ink(.ink)), y: -30)]
    }

    /// How much higher a turban is than the other hair: Smart Dad's bulb rises by it.
    private static let turbanRise = 5.0

    /// Wrapped in the hero's own tint, full and round: folds rise from both sides to meet over the forehead.
    private static func turban(_ tint: HeroInk) -> ArtNode {
        // Each fold's centre on the right, lowest first, and its length.
        let folds: [(centre: ArtVector, length: Double)] = [
            (ArtVector(x: 11, y: -42), 23), (ArtVector(x: 10.5, y: -47.2), 22), (ArtVector(x: 8.8, y: -52.4), 18),
            (ArtVector(x: 5.5, y: -57), 11)
        ]
        return .group("turban", [
            .shape("wrap", .ellipse, 48, 34, .solid(.ink(tint)), y: -45,
                   clip: .rect(x: 0, y: 0, width: 48, height: 24.5)),
            .shape("front", .trapezoid(topRatio: 0), 13, 6.5, .solid(.ink(.ink, 0.35)), y: -40.7)
        ] + folds.enumerated().flatMap { index, fold in
            [("left", -1.0), ("right", 1.0)].map { name, side in
                .shape("fold.\(name).\(index)", .capsule, fold.length, 1.3, .solid(.ink(.ink, 0.3)),
                       x: side * fold.centre.x, y: fold.centre.y, rotation: .degrees(side * 24))
            }
        })
    }

    private static func headband(sway: Double) -> ArtNode {
        let tails: [ArtNode] = [-12.0, 14.0].enumerated().map { index, tilt in
            // Anchored at the top of the 4 × 13 tail.
            .shape("tail.\(index)", .capsule, 4, 13, .solid(.ink(.gold)), x: -22, y: -33,
                   rotation: .degrees(tilt + sway * 2, y: -6.5))
        }
        return .group("headband", tails + [.shape("band", .capsule, 44, 6, .solid(.ink(.gold)), y: -39)])
    }

    /// Smart Dad's glasses are on his face (`head`); the bulb is his own.
    private static func idea(glow: Double, rise: Double) -> ArtNode {
        ArtNode(
            part: "bulb", content: .symbol("lightbulb.fill", pointSize: 15, color: .ink(.gold)),
            offset: ArtVector(x: 0, y: -66 - rise), opacity: 0.35 + 0.65 * glow,
            effects: [.glow(color: .ink(.gold, 0.8 * glow), radius: 6 * glow)]
        )
    }

    private static func toque(sway: Double) -> ArtNode {
        let puffs: [ArtNode] = [("left", -11.0), ("middle", 0.0), ("right", 11.0)].map { name, side in
            .shape("puff.\(name)", .circle, 19, 19, .gradient(.ink(.chef), .ink(.chefShade)), x: side,
                   y: side == 0 ? -61 : -57)
        }
        return .group(
            "toque",
            puffs + [
                .shape("band", .roundedRectangle(cornerRadius: 3), 36, 13, .gradient(.ink(.chef), .ink(.chefShade)),
                       y: -45),
                .shape("band.edge", .roundedRectangle(cornerRadius: 3), 36, 13,
                       .stroke(.ink(.chefShade), ArtStroke(width: 1)), y: -45)
            ],
            // Was anchored at the bottom of the toque's stack, 36 × 19 (the widest and tallest of its parts, centred),
            // so 9.5 below its centre: not the band's bottom edge.
            rotation: .degrees(sway * 0.4, y: 9.5)
        )
    }

    private static func hardHat() -> ArtNode {
        .group("hardHat", [
            .shape("dome", .ellipseArc(start: 0.5, end: 1), 46, 34, .gradient(.ink(.gold), .ink(.orange)), y: -40),
            .shape("shine", .roundedRectangle(cornerRadius: 2), 5, 14, .solid(.ink(.highlight, 0.45)), y: -49),
            .shape("brim", .capsule, 53, 5, .solid(.ink(.gold)), y: -39.5)
        ])
    }

    /// Drawn behind the body. Only Super Dad wears a cape, anchored at the top of its 62 × 58 frame.
    static func backGear(style: HeroAvatar.Style, sway: Double) -> ArtNode? {
        guard style == .hero else { return nil }
        return .shape("cape", .trapezoid(topRatio: 0.55), 62, 58, .gradient(.ink(.gold), .ink(.orange)), y: 25,
                      rotation: .degrees(sway * 1.4, y: -29))
    }

    /// What the dad holds in his right hand, laid out around the hand's centre.
    static func heldItem(style: HeroAvatar.Style, sway: Double) -> ArtNode? {
        switch style {
        case .hero: nil
        case .cool: skateboard(sway: sway)
        case .strong: dumbbell()
        case .smart: book(sway: sway)
        case .chef: spatula(sway: sway)
        case .fixer: wrench(sway: sway)
        }
    }

    private static func skateboard(sway: Double) -> ArtNode {
        .group(
            "skateboard",
            [
                .shape("wheel.top", .circle, 6, 6, .solid(.ink(.ink)), x: 6, y: -17),
                .shape("wheel.bottom", .circle, 6, 6, .solid(.ink(.ink)), x: 6, y: 17),
                .shape("deck", .capsule, 10, 50, .gradient(.ink(.wood), .ink(.leather))),
                .shape("stripe", .capsule, 2.5, 34, .solid(.ink(.gold)))
            ],
            x: 5, y: 7,
            // Anchored at the bottom of the 10 × 50 board.
            rotation: .degrees(4 + sway * 0.3, y: 25)
        )
    }

    /// Was an `HStack(spacing: 0)` of 7, 12 and 7: 26 wide.
    private static func dumbbell() -> ArtNode {
        .group("dumbbell", [
            .shape("weight.left", .roundedRectangle(cornerRadius: 2), 7, 15, .solid(.ink(.ink)), x: -9.5),
            .shape("bar", .rectangle, 12, 4, .solid(.ink(.steel))),
            .shape("weight.right", .roundedRectangle(cornerRadius: 2), 7, 15, .solid(.ink(.ink)), x: 9.5)
        ])
    }

    private static func book(sway: Double) -> ArtNode {
        .group(
            "book",
            [
                .shape("cover", .roundedRectangle(cornerRadius: 2), 16, 20, .gradient(.ink(.blue), .ink(.navyShade))),
                // Was an `overlay(alignment: .trailing)` padded by 1 on the trailing side: 8 − 1 − 1.25 from the
                // 16-wide cover's centre.
                .shape("pages", .rectangle, 2.5, 17, .solid(.ink(.chef)), x: 5.75),
                .shape("label", .capsule, 7, 2, .solid(.ink(.gold)), x: -1.5, y: -4)
            ],
            x: 3, y: 3,
            rotation: .degrees(sway * 0.5)
        )
    }

    /// Was a `VStack(spacing: -1)` of the head (12 × 14) and the handle (3.5 × 26): 39 high, anchored at the bottom.
    private static func spatula(sway: Double) -> ArtNode {
        .group(
            "spatula",
            [
                .group("blade", [
                    .shape("plate", .roundedRectangle(cornerRadius: 2), 12, 14,
                           .gradient(.ink(.steel), .ink(.steelShade))),
                    // Was an `HStack(spacing: 2.5)` of two 1.5-wide slots.
                    .shape("slot.left", .capsule, 1.5, 8, .solid(.ink(.ink, 0.35)), x: -2),
                    .shape("slot.right", .capsule, 1.5, 8, .solid(.ink(.ink, 0.35)), x: 2)
                ], y: -12.5),
                .shape("handle", .capsule, 3.5, 26, .solid(.ink(.wood)), y: 6.5)
            ],
            y: -14,
            rotation: .degrees(8 + sway * 1.5, y: 19.5)
        )
    }

    /// Was a `VStack(spacing: -3)` of the head (14) and the handle (5 × 26): 37 high, anchored at the bottom.
    private static func wrench(sway: Double) -> ArtNode {
        .group(
            "wrench",
            [
                .group("head", [
                    .shape("head", .circle, 14, 14, .gradient(.ink(.steel), .ink(.steelShade))),
                    // Was an `overlay(alignment: .top)`: the 5 × 7 jaw's centre 3.5 below the head's top.
                    .shape("jaw", .rectangle, 5, 7, .solid(.ink(.ink, 0.55)), y: -3.5)
                ], y: -11.5),
                .shape("handle", .capsule, 5, 26, .gradient(.ink(.steel), .ink(.steelShade)), y: 5.5)
            ],
            y: -14,
            rotation: .degrees(8 + sway * 1.5, y: 18.5)
        )
    }
}

// MARK: - Shapes (their outlines are `HeroShapePaths`')

struct HeroTrapezoid: Shape {
    let topRatio: CGFloat

    func path(in rect: CGRect) -> Path {
        Path(HeroShapePaths.trapezoid(topRatio: topRatio, in: ShapeRect(rect)))
    }
}

struct HeroShieldShape: Shape {
    func path(in rect: CGRect) -> Path {
        Path(HeroShapePaths.shield(in: ShapeRect(rect)))
    }
}

struct HeroCrestLetter: Shape {
    func path(in rect: CGRect) -> Path {
        Path(HeroShapePaths.crestLetter(in: ShapeRect(rect)))
    }
}

/// Animatable, so the smile morphs into the grin.
struct HeroMouth: Shape {
    var openness: CGFloat

    var animatableData: CGFloat {
        get { openness }
        set { openness = newValue }
    }

    func path(in rect: CGRect) -> Path {
        Path(HeroShapePaths.mouth(openness: openness, in: ShapeRect(rect)))
    }
}

extension HeroAvatar.Style {
    /// The lower edge of the cap, the toque or the hard hat, which hair under it stays below; `nil` without a hat.
    /// Strong Dad's band goes across free hair.
    var hatEdge: Double? {
        switch self {
        case .cool: -38
        case .chef: -38.5
        case .fixer: -37
        case .hero, .strong, .smart: nil
        }
    }
}

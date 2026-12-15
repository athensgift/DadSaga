import DesignSystem
import Foundation

/// A child as a description (ADR-0094), as `HeroFigureArt` is the dad: pure builders in the child's design canvas,
/// parts placed from the canvas centre and listed back to front. Every stage stands on the same ground line, so
/// children of different ages side by side keep their real height difference.
///
/// Where SwiftUI's layout placed a part before (a stack, an alignment, an anchor), the number it gave is written out,
/// with a comment giving the frame it comes from.
enum ChildFigureArt {
    static let canvas = ArtSize(width: 80, height: 120)
    /// Between the bottom of the canvas and the ground the child stands on.
    static let groundInset: Double = 6
    /// The ground line, below the canvas centre.
    private static let ground: Double = 54

    // The figure's inputs, as the golden records them.
    // swiftlint:disable:next function_parameter_count
    static func figure(
        stage: ChildAvatar.Stage, gender: ChildAvatar.Gender, skin: AvatarSkin, traits: ChildAvatar.Traits,
        features: ChildFeatures = .standard, pose: HeroPose, isCheering: Bool
    ) -> ArtNode {
        var features = features
        // A style a baby can't wear stays the dad's choice for later, also while the baby walks.
        if stage == .baby, let hair = features.hair, !ChildFeatures.Hair.ofABaby.contains(hair) { features.hair = .short }
        // A baby who has taken first steps stands like a toddler.
        let stage = stage == .baby && traits.contains(.walks) ? .toddler : stage
        let body = Body(stage: stage, gender: gender, skin: skin, traits: traits, features: features, pose: pose,
                        isCheering: isCheering)
        let shadow = ArtNode.shape("shadow", .ellipse, isCheering ? 26 : 40, 7, .solid(.ink(.ink, 0.13)), y: ground)
        // Scaled about the ground point, so the feet stay on the ground.
        let child = ArtNode.group(
            "child", body.parts,
            y: ground + (stage == .baby ? 0 : pose.bob * 0.6) + (isCheering ? -12 : 0),
            scale: ArtScale(x: body.proportions.scale, y: body.proportions.scale)
        )
        return .group("figure", [shadow, child])
    }

    /// Body proportions per stage, in the stage's own units (before `scale`). Younger: bigger head, shorter legs.
    struct Proportions {
        let scale: Double
        let headRadius: Double
        let torso: ArtSize
        let legHeight: Double

        init(_ stage: ChildAvatar.Stage) {
            switch stage {
            case .baby: self.init(scale: 0.6, headRadius: 22, torso: ArtSize(width: 32, height: 26), legHeight: 0)
            case .toddler: self.init(scale: 0.7, headRadius: 21, torso: ArtSize(width: 30, height: 25), legHeight: 15)
            case .preschooler:
                self.init(scale: 0.84, headRadius: 20, torso: ArtSize(width: 30, height: 28), legHeight: 21)
            case .kid: self.init(scale: 0.97, headRadius: 19, torso: ArtSize(width: 31, height: 32), legHeight: 27)
            }
        }

        private init(scale: Double, headRadius: Double, torso: ArtSize, legHeight: Double) {
            self.scale = scale
            self.headRadius = headRadius
            self.torso = torso
            self.legHeight = legHeight
        }
    }
}

// MARK: - The body

private struct Body {
    let stage: ChildAvatar.Stage
    let gender: ChildAvatar.Gender
    let skin: AvatarSkin
    let traits: ChildAvatar.Traits
    let features: ChildFeatures
    let pose: HeroPose
    let isCheering: Bool

    var proportions: ChildFigureArt.Proportions { ChildFigureArt.Proportions(stage) }
    private var radius: Double { proportions.headRadius }
    private var torso: ArtSize { proportions.torso }
    private var torsoBottom: Double { stage == .baby ? -8 : -proportions.legHeight }
    private var torsoCentre: Double { torsoBottom - torso.height / 2 }
    private var headCentre: Double { torsoBottom - torso.height - radius + 5 }
    private var hair: ArtColor { .hair(features.hairColor?.tone ?? skin.naturalHair.tones.hair) }
    private var chosenHair: ChildHair? {
        features.hair.map {
            ChildHair(style: $0, stage: stage, radius: radius, color: hair, scalp: .skin(skin, .shade), sway: pose.sway)
        }
    }
    private var clothes: ArtPaint { .gradient(.clothes(stage, .base), .clothes(stage, .shade)) }
    private static let sides: [(name: String, side: Double)] = [("left", -1), ("right", 1)]

    /// Back to front, as the ground line's group draws them.
    var parts: [ArtNode] {
        [
            stage == .kid ? backpack : nil,
            hairBehind,
            legs,
            torsoNode,
            arm(Self.sides[0]),
            arm(Self.sides[1]),
            head,
            hairOnTop,
            face,
            traits.contains(.partyHat) ? partyHat : nil,
            stage == .toddler ? teddy : nil
        ].compactMap { $0 }
    }

    private var backpack: ArtNode {
        .shape("backpack", .roundedRectangle(cornerRadius: 7), torso.width + 8, torso.height - 2,
               .gradient(.ink(.blue), .ink(.navyShade)), y: torsoCentre - 2)
    }

    private var legs: ArtNode {
        let parts: [ArtNode] = Self.sides.flatMap { name, side -> [ArtNode] in
            if stage == .baby {
                // Sitting: short legs pointing forward and out.
                return [
                    .shape("leg.\(name)", .capsule, 22, 12, clothes, x: side * 12, y: -5,
                           rotation: .degrees(side * 18)),
                    .shape("foot.\(name)", .circle, 10, 10, .solid(.skin(skin, .base)), x: side * 23, y: -2)
                ]
            }
            let legHeight = proportions.legHeight
            return [
                .shape("leg.\(name)", .roundedRectangle(cornerRadius: 4), 10, legHeight + 2,
                       .solid(stage == .toddler ? .skin(skin, .base) : .ink(.cloth)), x: side * 7, y: -legHeight / 2),
                .shape("shoe.\(name)", .capsule, 14, 7, .solid(.ink(stage == .kid ? .highlight : .leather)),
                       x: side * 8.5, y: -2),
                .shape("shoeEdge.\(name)", .capsule, 14, 7, .strokeBorder(.ink(.ink, 0.25), ArtStroke(width: 1)),
                       x: side * 8.5, y: -2)
            ]
        }
        return .group("legs", parts)
    }

    private var torsoNode: ArtNode {
        var parts: [ArtNode] = [
            .shape("body", .roundedRectangle(cornerRadius: stage == .baby ? 14 : 11), torso.width, torso.height, clothes)
        ]
        switch stage {
        case .baby:
            parts.append(ArtNode(part: "star", content: .symbol("star.fill", pointSize: 9, color: .ink(.highlight, 0.85))))
        case .toddler:
            // Dungarees bib and straps' buttons.
            parts.append(.shape("bib", .roundedRectangle(cornerRadius: 3), 16, 12, .solid(.clothes(stage, .shade)), y: 5))
            parts += Self.sides.map { name, side in
                .shape("button.\(name)", .circle, 3, 3, .solid(.ink(.gold)), x: side * 6)
            }
        case .preschooler:
            // The highlight was the badge's overlay: centred on it.
            parts.append(.shape("badge", .circle, 9, 9, .solid(.ink(.gold)), y: 1))
            parts.append(.shape("badgeCentre", .circle, 3, 3, .solid(.ink(.highlight)), y: 1))
        case .kid:
            parts += Self.sides.map { name, side in
                .shape("strap.\(name)", .capsule, 4, torso.height - 4, .solid(.ink(.navyShade)), x: side * 9)
            }
        }
        return .group("torso", parts, y: torsoCentre)
    }

    /// The sleeve and the hand were a `VStack(spacing: -2)`, `sleeveHeight + 6` high, turned about its top.
    private func arm(_ side: (name: String, side: Double)) -> ArtNode {
        let angle = isCheering ? side.side * 150 : side.side * (10 + pose.sway * 0.6)
        let sleeveHeight: Double = stage == .baby ? 12 : 16
        let sleeve = ArtPaint.solid(.clothes(stage, .shade))
        return .group(
            "arm.\(side.name)",
            [
                .shape("sleeve", .capsule, 8, sleeveHeight, sleeve, y: -3),
                .shape("sleeveEdge", .capsule, 8, sleeveHeight, .strokeBorder(.ink(.ink, 0.12), ArtStroke(width: 1)),
                       y: -3),
                .shape("hand", .circle, 8, 8, .solid(.skin(skin, .base)), y: sleeveHeight / 2 - 1)
            ],
            x: side.side * (torso.width / 2 + 1), y: torsoCentre - torso.height / 2 + 11,
            rotation: .degrees(angle, y: -(sleeveHeight + 6) / 2)
        )
    }

    private var head: ArtNode {
        .group(
            "head",
            Self.sides.map { name, side in
                .shape("ear.\(name)", .circle, 8, 8, .solid(.skin(skin, .shade)), x: side * radius)
            } + [.shape("face", .circle, radius * 2, radius * 2, .solid(.skin(skin, .base)))],
            y: headCentre
        )
    }

    private var face: ArtNode {
        var parts: [ArtNode] = Self.sides.flatMap { name, side -> [ArtNode] in
            [
                .group(
                    "eye.\(name)",
                    [
                        .shape("eye", .ellipse, 6, 7, .solid(.ink(.ink))),
                        .shape("glint", .circle, 2, 2, .solid(.ink(.highlight)), x: pose.look * 0.5 + 1, y: -1.5)
                    ],
                    x: side * radius * 0.4, y: 1, scale: ArtScale(x: 1, y: pose.eyeScale)
                ),
                .shape("blush.\(name)", .circle, 7, 5, .solid(.ink(.blush, 0.5)), x: side * radius * 0.62, y: 8)
            ]
        }
        if stage == .baby && traits.isDisjoint(with: [.smile, .tooth]) {
            parts.append(.group(
                "dummy",
                [
                    .shape("shield", .ellipse, 12, 7, .solid(.ink(.teal))),
                    .shape("ring", .circle, 4, 4, .solid(.ink(.highlight)))
                ],
                y: 11
            ))
        } else {
            parts.append(.shape("mouth", .mouth(openness: isCheering ? 1 : 0), 9, 6, .solid(.ink(.ink, 0.85)), y: 10))
        }
        // Above the mouth.
        if traits.contains(.tooth) {
            parts.append(.shape("tooth", .roundedRectangle(cornerRadius: 0.8), 3, 3, .solid(.ink(.highlight)), y: 9))
        }
        switch features.glasses {
        case .round: parts.append(frames(.circle, height: 12.5))
        case .square: parts.append(frames(.roundedRectangle(cornerRadius: 2.5), height: 11))
        case nil: break
        }
        return .group("face", parts, y: headCentre)
    }

    /// Two rims around the eyes and a bridge, in the dad's ink.
    private func frames(_ rim: ArtShape, height: Double) -> ArtNode {
        let width = 12.5
        return .group("glasses", Self.sides.map { name, side in
            .shape("rim.\(name)", rim, width, height, .stroke(.ink(.ink), ArtStroke(width: 1.6)),
                   x: side * radius * 0.4, y: 1)
        } + [.shape("bridge", .rectangle, radius * 0.8 - width, 1.6, .solid(.ink(.ink)), y: 1)])
    }

    // MARK: Accessories

    /// The cone and the pompom were a `ZStack(alignment: .top)`, 16 × 19, turned about its bottom: the pompom's centre
    /// 3 below the top, moved up 3.
    private var partyHat: ArtNode {
        .group(
            "partyHat",
            [
                .shape("cone", .trapezoid(topRatio: 0), 16, 19, .gradient(.ink(.orange), .ink(.gold))),
                .shape("pompom", .circle, 6, 6, .solid(.ink(.highlight)), y: -9.5)
            ],
            x: 4, y: headCentre - radius - 6, rotation: .degrees(12 + pose.sway * 0.5, y: 9.5)
        )
    }

    private var teddy: ArtNode {
        .group(
            "teddy",
            Self.sides.map { name, side in
                .shape("ear.\(name)", .circle, 6, 6, .solid(.ink(.wood)), x: side * 5, y: -8)
            } + [
                .shape("head", .circle, 13, 13, .solid(.ink(.wood)), y: -3),
                .shape("body", .ellipse, 14, 15, .solid(.ink(.wood)), y: 8),
                .shape("eye", .circle, 2, 2, .solid(.ink(.ink)), y: -3)
            ],
            x: torso.width / 2 + 4, y: torsoCentre + 6, rotation: .degrees(-10 + pose.sway)
        )
    }

    // MARK: Hair

    /// Hair that hangs behind the head (ponytails, pigtails), drawn before it.
    private var hairBehind: ArtNode? {
        if let chosenHair {
            let parts = chosenHair.behind
            return parts.isEmpty ? nil : .group("hairBehind", parts, y: headCentre)
        }
        return switch (stage, gender) {
        case (.preschooler, .girl):
            .group("hairBehind", Self.sides.map { name, side in
                .shape("pigtail.\(name)", .capsule, 9, 18, .solid(hair), x: side * (radius + 3), y: -2,
                       rotation: .degrees(side * (25 + pose.sway), y: -9))
            }, y: headCentre)
        case (.kid, .girl):
            .group("hairBehind", [
                .shape("ponytail", .capsule, 12, 32, .solid(hair), x: radius + 2, y: -radius * 0.2,
                       rotation: .degrees(28 + pose.sway, y: -16))
            ], y: headCentre)
        default: nil
        }
    }

    /// Hair over the head and what is worn in it, centred on the head.
    private var hairOnTop: ArtNode {
        .group("hair", (chosenHair?.onTop ?? todaysHair) + accessory, y: headCentre)
    }

    /// 1.0's, by age and gender.
    private var todaysHair: [ArtNode] {
        switch (stage, gender) {
        case (.baby, _): [ChildHair.curl(radius: radius, color: hair)]
        case (.toddler, .boy): ChildHair.tufted(radius: radius, color: hair)
        case (.toddler, .girl):
            [ChildHair.cap(radius: radius, depth: 0.6, color: hair)] + ChildHair.buns(radius: radius, color: hair)
        case (.preschooler, .boy), (.kid, .boy): ChildHair.fringed(radius: radius, stage: stage, color: hair)
        case (.preschooler, .girl): [ChildHair.cap(radius: radius, depth: 0.8, color: hair)]
        case (.kid, .girl): [ChildHair.cap(radius: radius, depth: 0.9, color: hair)]
        }
    }

    /// The dad's choice, in one form for every age and gender, or 1.0's.
    private var accessory: [ArtNode] {
        switch features.accessory {
        case .off: []
        case .bow: [bow]
        case .clip:
            // The edge keeps the gold apart from blond hair.
            [
                .shape("clip", .capsule, 10, 4, .solid(.ink(.gold)), x: -radius * 0.62, y: -radius * 0.6,
                       rotation: .degrees(-38)),
                .shape("clipEdge", .capsule, 10, 4, .strokeBorder(.ink(.ink, 0.45), ArtStroke(width: 0.8)),
                       x: -radius * 0.62, y: -radius * 0.6, rotation: .degrees(-38))
            ]
        case .headband:
            [.shape("headband", .ellipseArc(start: 0.5, end: 1), radius * 2 + 2, radius * 1.5,
                    .stroke(.ink(.teal), ArtStroke(width: 4, cap: .round)), y: -radius * 0.05)]
        case nil:
            switch (stage, gender) {
            case (.baby, .girl): [bow]
            case (.preschooler, .girl):
                Self.sides.map { name, side in
                    .shape("clip.\(name)", .circle, 4, 4, .solid(.ink(.gold)), x: side * (radius + 1), y: -radius * 0.45)
                }
            case (.kid, .girl): [.shape("band", .capsule, 9, 4, .solid(.ink(.orange)), x: radius * 0.7, y: -radius * 0.55)]
            default: []
            }
        }
    }

    /// Two triangles pointing at each other. They were two `triangle.fill` symbols at 6 points in an
    /// `HStack(spacing: -1)`: each glyph 6.2 × 5.6 in a frame 7.35 wide, so centred at ±(7.35 − 1) / 2.
    private var bow: ArtNode {
        .group(
            "bow",
            [
                .shape("left", .trapezoid(topRatio: 0), 6.2, 5.6, .solid(.ink(.orange)), x: -3.2,
                       rotation: .degrees(90)),
                .shape("right", .trapezoid(topRatio: 0), 6.2, 5.6, .solid(.ink(.orange)), x: 3.2,
                       rotation: .degrees(-90))
            ],
            x: radius * 0.55, y: -radius * 0.7
        )
    }
}

// MARK: - Clothes

extension ChildAvatar.Stage {
    /// A garment's colour and its shade, recorded in `contract/hero-art/palette.json` (ADR-0094).
    enum Clothes: String, CaseIterable, Sendable { case base, shade }

    func clothesPair(_ part: Clothes) -> ColorPair {
        switch (self, part) {
        case (.baby, .base): ColorPair(light: 0xF4C95D, dark: 0xF6D47A)
        case (.baby, .shade): ColorPair(light: 0xD9A82E, dark: 0xD9A82E)
        case (.toddler, .base): ColorPair(light: 0x5B8DEF, dark: 0x7FA6F5)
        case (.toddler, .shade): ColorPair(light: 0x3B66C4, dark: 0x5B82D6)
        case (.preschooler, .base): ColorPair(light: 0x3FA56B, dark: 0x56C083)
        case (.preschooler, .shade): ColorPair(light: 0x2C7A4C, dark: 0x3F9663)
        case (.kid, .base): ColorPair(light: 0xF08A4B, dark: 0xF5A06A)
        case (.kid, .shade): ColorPair(light: 0xC9672C, dark: 0xD9804A)
        }
    }
}

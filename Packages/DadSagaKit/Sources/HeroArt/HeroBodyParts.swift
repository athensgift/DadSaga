import Foundation

// The parts every dad shares: legs, arms and head. Coordinates are in the figure's design canvas.

extension HeroFigureArt {
    /// Left leg first.
    static func legs(style: HeroAvatar.Style) -> ArtNode {
        let sides: [(name: String, side: Double)] = [("left", -9), ("right", 9)]
        return .group("legs", sides.flatMap { name, side in
            [
                .shape("trouser.\(name)", .roundedRectangle(cornerRadius: 5), 13, 22, .solid(style.trousers),
                       x: side, y: 40),
                .shape("shoe.\(name)", .roundedRectangle(cornerRadius: 4), 17, 11, .solid(style.shoes),
                       x: side * 1.15, y: 51.5),
                .shape("cuff.\(name)", .capsule, 15, 4, .solid(style.cuff), x: side * 1.05, y: 46.5),
                .shape("sole.\(name)", .capsule, 18, 3, .solid(.ink(.ink)), x: side * 1.15, y: 56.5)
            ]
        })
    }

    /// An arm turned by `angle` about its shoulder. What the hand holds is counter-rotated, so it stays upright while
    /// the arm moves.
    static func arm( // swiftlint:disable:this function_parameter_count
        style: HeroAvatar.Style, isRight: Bool, angle: Double, sway: Double, equipment: HeroEquipment, skin: AvatarSkin
    ) -> ArtNode {
        let held: ArtNode? = if isRight {
            heldItem(style: style, sway: sway)
        } else {
            equipment.item(in: .leftHand).map { leftHandItem($0, glow: 0.5 + sway / 8) }
        }
        let hand = ArtNode.group(
            "hand",
            [
                .shape("palm", .circle, 10, 10, .solid(.skin(skin, .base))),
                held.map { .group("held", [$0], rotation: .degrees(-angle)) }
            ].compactMap { $0 },
            // Was a `VStack(spacing: -3)` of the sleeve (22 high), the cuff (6) and the hand (10): 32 high, so the
            // sleeve's centre is 5 above the stack's, the cuff's 6 below and the hand's 11 below.
            y: 11
        )
        return .group(
            isRight ? "arm.right" : "arm.left",
            [
                .shape("sleeve", .capsule, style.armWidth, 22, style.sleeve(skin), y: -5),
                .shape("cuff", .capsule, style.armWidth + 1, 6, .solid(style.cuff), y: 6),
                hand
            ],
            x: isRight ? style.shoulderOffset : -style.shoulderOffset, y: 14,
            // Anchored at the top of the 32-high stack.
            rotation: .degrees(angle, y: -16)
        )
    }

    /// The head, with the dad's own features. `glasses` is what he wears once his archetype has had its say
    /// (`Style.wornGlasses`).
    static func head(
        pose: HeroPose, isCheering: Bool, glasses: HeroFeatures.Glasses, features: HeroFeatures, skin: AvatarSkin
    ) -> ArtNode {
        let hair = features.hairColor
        let sides: [(name: String, side: Double)] = [("left", -1), ("right", 1)]
        var parts: [ArtNode] = []
        if features.hair == .long { parts.append(longHairBehind(hair)) }
        parts += sides.map { name, side in
            .shape("ear.\(name)", .circle, 8, 8, .solid(.skin(skin, .shade)), x: side * 20, y: -23)
        }
        parts.append(.shape("face", .circle, 40, 40, .solid(.skin(skin, .base)), y: -24))
        parts.append(hairOnTop(features))
        parts += sides.map { name, side in
            .shape("blush.\(name)", .circle, 7, 7, .solid(.ink(.blush, 0.55)), x: side * 13, y: -22.5)
        }
        parts.append(beard(features, isCheering: isCheering))
        parts += sides.flatMap { name, side in
            [
                eye(pose: pose).placed("eye.\(name)", x: side * 8, y: -28),
                .shape("brow.\(name)", .capsule, 9, 2.5, .solid(.hair(hair)), x: side * 8, y: isCheering ? -36.5 : -35,
                       rotation: .degrees(side < 0 ? 8 : -8))
            ]
        }
        parts.append(.shape("nose", .ellipse, 6, 5, .solid(.skin(skin, .shade)), y: -23.5))
        if glasses == .round { parts.append(roundGlasses()) }
        return .group("head", parts)
    }

    // MARK: Hair

    private static func hairOnTop(_ features: HeroFeatures) -> ArtNode {
        let hair = features.hairColor
        switch features.hair {
        case .short, .long:
            return .group("hair", [
                .shape("dome", .ellipseArc(start: 0.5, end: 1), 42, 26, .solid(.hair(hair)), y: -39),
                .shape("sideburn.left", .capsule, 5, 11, .solid(.hair(hair)), x: -19, y: -34),
                .shape("sideburn.right", .capsule, 5, 11, .solid(.hair(hair)), x: 19, y: -34)
            ])
        case .curly:
            // Where the curls sit along the top of the head.
            let curls: [(x: Double, y: Double)] = [(-15, -37), (-7.5, -41.5), (0, -43), (7.5, -41.5), (15, -37)]
            return .group("hair", curls.enumerated().map { index, curl in
                .shape("curl.\(index)", .circle, 14, 14, .solid(.hair(hair)), x: curl.x, y: curl.y)
            } + [
                .shape("curl.left", .circle, 7, 7, .solid(.hair(hair)), x: -19.5, y: -32),
                .shape("curl.right", .circle, 7, 7, .solid(.hair(hair)), x: 19.5, y: -32)
            ])
        case .shaved:
            // No hair to speak of: a faint shadow of it and a highlight on the scalp. The shadow is the top of the
            // head itself, so it never stands out above the scalp.
            return .group("hair", [
                .shape("shadow", .circle, 40, 40, .solid(.hair(hair, 0.22)), y: -24,
                       clip: .rect(x: 0, y: 0, width: 40, height: 10)),
                .shape("shine", .capsule, 10, 3, .solid(.ink(.highlight, 0.45)), x: -7, y: -41,
                       rotation: .degrees(-18))
            ])
        }
    }

    /// Down to the jaw on both sides of the face, behind the head, so it shows under every hat.
    private static func longHairBehind(_ hair: HeroFeatures.HairColor) -> ArtNode {
        .shape("hair.back", .roundedRectangle(cornerRadius: 12), 48, 36, .gradient(.hair(hair), .hair(hair, 0.9)),
               y: -28)
    }

    // MARK: Face

    private static func eye(pose: HeroPose) -> ArtNode {
        .group(
            "eye",
            [
                .shape("white", .ellipse, 9, 10, .solid(.ink(.highlight))),
                .shape("pupil", .circle, 5.5, 5.5, .solid(.ink(.ink)), x: pose.look),
                .shape("glint", .circle, 1.8, 1.8, .solid(.ink(.highlight)), x: pose.look + 1.2, y: -1.2)
            ],
            scale: ArtScale(x: 1, y: pose.eyeScale)
        )
    }

    private static func roundGlasses() -> ArtNode {
        .group("glasses", [
            .shape("rim.left", .circle, 13, 13, .stroke(.ink(.ink), ArtStroke(width: 1.8)), x: -8, y: -28),
            .shape("rim.right", .circle, 13, 13, .stroke(.ink(.ink), ArtStroke(width: 1.8)), x: 8, y: -28),
            .shape("bridge", .rectangle, 4, 1.8, .solid(.ink(.ink)), y: -28)
        ])
    }

    private static func beard(_ features: HeroFeatures, isCheering: Bool) -> ArtNode {
        let hair = features.hairColor
        var parts: [ArtNode] = []
        switch features.beard {
        case .full:
            parts.append(jaw(hair, height: 18))
            parts.append(.shape("moustache", .capsule, 19, 6, .solid(.hair(hair)), y: -20))
        case .short:
            // Up to the top of the smile (y -17), so the whole smile sits on the beard.
            parts.append(jaw(hair, height: 14))
            parts.append(.shape("moustache", .capsule, 15, 4, .solid(.hair(hair)), y: -19.5))
        case .none:
            break
        }
        parts.append(mouth(isCheering: isCheering, hasBeard: features.beard != .none))
        return .group("beard", parts)
    }

    /// The bottom of the face, `height` high, in the hair's colour.
    private static func jaw(_ hair: HeroFeatures.HairColor, height: Double) -> ArtNode {
        .shape("jaw", .circle, 40, 40, .gradient(.hair(hair), .hair(hair, 0.85)), y: -24,
               clip: .rect(x: 0, y: 40 - height, width: 40, height: height))
    }

    /// The inner mouth is always there, transparent at rest, so the cheer's spring fades it in.
    private static func mouth(isCheering: Bool, hasBeard: Bool) -> ArtNode {
        let shape = ArtShape.mouth(openness: isCheering ? 1 : 0)
        var parts: [ArtNode] = [
            .shape("lips", shape, 12, 9, .solid(.ink(.highlight))),
            // Scaled about the top of the 12 × 9 mouth.
            .shape("inner", shape, 12, 9, .solid(.ink(.ink)), y: 1.2, scale: ArtScale(x: 0.62, y: 0.62,
                   pivot: ArtVector(x: 0, y: -4.5)), opacity: isCheering ? 1 : 0)
        ]
        // Without a beard behind it, a white smile needs an outline to read on skin.
        if !hasBeard { parts.append(.shape("outline", shape, 12, 9, .stroke(.ink(.ink), ArtStroke(width: 1)))) }
        return .group("mouth", parts, y: hasBeard ? -12.5 : -14)
    }
}

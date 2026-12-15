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

    /// The head, with the dad's own features. `glasses` is what he wears once his hero and his choice have met
    /// (`Style.wornGlasses`); `hatEdge` is the lower edge of his hero's hat, `nil` without one. Hair is in
    /// `HeroHair.swift`, beards in `HeroBeard.swift`.
    static func head( // swiftlint:disable:this function_parameter_count
        pose: HeroPose, isCheering: Bool, glasses: WornGlasses, features: HeroFeatures, skin: AvatarSkin,
        hatEdge: Double?
    ) -> ArtNode {
        let tones = features.hairColor.tones
        let sides: [(name: String, side: Double)] = [("left", -1), ("right", 1)]
        var parts = hairBehind(features, skin: skin, hatEdge: hatEdge)
        parts += sides.map { name, side in
            .shape("ear.\(name)", .circle, 8, 8, .solid(.skin(skin, .shade)), x: side * 20, y: -23)
        }
        parts.append(.shape("face", .circle, 40, 40, .solid(.skin(skin, .base)), y: -24))
        if let hair = hairOnTop(features, skin: skin, hatEdge: hatEdge) { parts.append(hair) }
        parts += sides.map { name, side in
            .shape("blush.\(name)", .circle, 7, 7, .solid(.ink(.blush, 0.55)), x: side * 13, y: -22.5)
        }
        parts.append(beard(features, isCheering: isCheering))
        parts += sides.flatMap { name, side in
            [
                eye(pose: pose).placed("eye.\(name)", x: side * 8, y: -28),
                .shape("brow.\(name)", .capsule, 9, 2.5, .solid(.hair(tones.brow)), x: side * 8, y: isCheering ? -36.5 : -35,
                       rotation: .degrees(side < 0 ? 8 : -8))
            ]
        }
        parts.append(.shape("nose", .ellipse, 6, 5, .solid(.skin(skin, .shade)), y: -23.5))
        switch glasses {
        case .round: parts.append(frames(.circle, height: 13))
        case .square: parts.append(frames(.roundedRectangle(cornerRadius: 2.5), height: 11.5))
        // The shades are Cool Dad's, drawn with his cap (`HeroGear.swift`).
        case .none, .shades: break
        }
        return .group("head", parts)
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

    /// Two rims 13 wide and a bridge.
    private static func frames(_ rim: ArtShape, height: Double) -> ArtNode {
        .group("glasses", [
            .shape("rim.left", rim, 13, height, .stroke(.ink(.ink), ArtStroke(width: 1.8)), x: -8, y: -28),
            .shape("rim.right", rim, 13, height, .stroke(.ink(.ink), ArtStroke(width: 1.8)), x: 8, y: -28),
            .shape("bridge", .rectangle, 4, 1.8, .solid(.ink(.ink)), y: -28)
        ])
    }
}

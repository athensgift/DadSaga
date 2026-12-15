import Foundation

// The dad's beard and the mouth it surrounds (ADR-0044, ADR-0131 §7).

extension HeroFigureArt {
    static func beard(_ features: HeroFeatures, isCheering: Bool) -> ArtNode {
        let tones = features.hairColor.tones
        let hair = ArtPaint.solid(.hair(tones.beard))
        var parts: [ArtNode] = []
        switch features.beard {
        case .full:
            parts = edged([jaw(tones.beard, height: 18)], tones.edge)
                + edged([.shape("moustache", .capsule, 19, 6, hair, y: -20)], tones.edge)
                + strands(tones.beardStrand, "beard", jawStrands, length: 5, width: 1.1)
        case .short:
            // Up to the top of the smile (y -17), so the whole smile sits on the beard.
            parts = edged([jaw(tones.beard, height: 14)], tones.edge)
                + edged([.shape("moustache", .capsule, 15, 4, hair, y: -19.5)], tones.edge)
                + strands(tones.beardStrand, "beard", jawStrands, length: 4, width: 1.1)
        case .long:
            parts = edged([
                .shape("tip", .ellipse, 20, 13, hair, y: -5.2),
                .shape("length", .ellipse, 29, 15, hair, y: -8.5),
                jaw(tones.beard, height: 18)
            ], tones.edge)
                + edged([.shape("moustache", .capsule, 19, 6, hair, y: -20)], tones.edge)
                + strands(tones.beardStrand, "beard", jawStrands + [HairStrand(-3, -3, 6), HairStrand(3, -3, -6)], length: 5,
                          width: 1.1)
        case .moustache:
            parts = edged(moustache(hair), tones.edge)
        case .goatee:
            parts = edged(moustache(hair) + [.shape("chin", .ellipse, 13, 8, hair, y: -5.5)], tones.edge)
                + strands(tones.beardStrand, "beard", [HairStrand(0, -5, 0)], length: 4, width: 1.1)
        case .stubble:
            parts = [
                .shape("stubble", .circle, 40, 40, .solid(.hair(tones.shadow, 0.24)), y: -24,
                       clip: .rect(x: 0, y: 25, width: 40, height: 15))
            ]
        case .none:
            break
        }
        let isOnBeard = [.full, .short, .long].contains(features.beard)
        // A white smile needs an outline to read on skin, and in a white beard.
        parts.append(mouth(isCheering: isCheering, isOnBeard: isOnBeard, isOutlined: !isOnBeard || tones.edge != nil))
        return .group("beard", parts)
    }

    private static let jawStrands = [
        HairStrand(-14, -16, -14), HairStrand(-9, -9.5, -24), HairStrand(9, -9.5, 24), HairStrand(14, -16, 14)
    ]

    /// The bottom of the face, `height` high, in the beard's tone.
    private static func jaw(_ tone: HairTone, height: Double) -> ArtNode {
        .shape("jaw", .circle, 40, 40, .gradient(.hair(tone), .hair(tone, 0.85)), y: -24,
               clip: .rect(x: 0, y: 40 - height, width: 40, height: height))
    }

    /// Alone on the lip, in two halves, between the nose and the smile.
    private static func moustache(_ hair: ArtPaint) -> [ArtNode] {
        [
            .shape("moustache.left", .ellipse, 11, 4.5, hair, x: -4.5, y: -19, rotation: .degrees(-12)),
            .shape("moustache.right", .ellipse, 11, 4.5, hair, x: 4.5, y: -19, rotation: .degrees(12))
        ]
    }

    /// The inner mouth is always there, transparent at rest, so the cheer's spring fades it in.
    private static func mouth(isCheering: Bool, isOnBeard: Bool, isOutlined: Bool) -> ArtNode {
        let shape = ArtShape.mouth(openness: isCheering ? 1 : 0)
        var parts: [ArtNode] = [
            .shape("lips", shape, 12, 9, .solid(.ink(.highlight))),
            // Scaled about the top of the 12 × 9 mouth.
            .shape("inner", shape, 12, 9, .solid(.ink(.ink)), y: 1.2, scale: ArtScale(x: 0.62, y: 0.62,
                   pivot: ArtVector(x: 0, y: -4.5)), opacity: isCheering ? 1 : 0)
        ]
        if isOutlined { parts.append(.shape("outline", shape, 12, 9, .stroke(.ink(.ink), ArtStroke(width: 1)))) }
        return .group("mouth", parts, y: isOnBeard ? -12.5 : -14)
    }
}

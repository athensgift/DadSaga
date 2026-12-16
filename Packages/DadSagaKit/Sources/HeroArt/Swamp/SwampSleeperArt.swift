import DesignSystem

/// The baby asleep in its cot, seen from the side (ADR-0141): flat on its back, so its face, its tummy and its toes are up.
/// It lies on the level of its own zero, where the mattress is, its head's centre above it and its feet to the left.
enum SwampSleeperArt {
    /// From the centre of the head down to the mattress.
    static let ground = 22.0

    private static let suit = ArtPaint.gradient(.clothes(.baby, .base), .clothes(.baby, .shade))
    private static let sleeve = ArtPaint.solid(.clothes(.baby, .shade))

    static func baby(_ cast: SwampCast) -> ArtNode {
        let skin = ArtPaint.solid(.skin(cast.childSkin, .base))
        return .group("baby", [
            .shape("leg.far", .capsule, 25, 11, sleeve, x: -64, y: 10, rotation: .degrees(24)),
            .shape("thigh", .capsule, 27, 14, suit, x: -60, y: 10, rotation: .degrees(30)),
            .shape("shin", .capsule, 22, 11, suit, x: -75, y: 11, rotation: .degrees(-38)),
            .shape("foot", .ellipse, 9, 14, sleeve, x: -84, y: 14, rotation: .degrees(-12)),
            .shape("body", .roundedRectangle(cornerRadius: 15), 46, 31, suit, x: -36, y: 6.5),
            head(cast),
            .shape("arm", .capsule, 24, 9, sleeve, x: -32, y: 12, rotation: .degrees(-12)),
            .shape("hand", .circle, 9, 9, skin, x: -44, y: 15)
        ], y: -ground)
    }

    /// Drawn looking to the left, then laid on its back: what it looks at is the ceiling.
    private static func head(_ cast: SwampCast) -> ArtNode {
        let radius = ChildFigureArt.Proportions(.baby).headRadius
        let skin = ArtPaint.solid(.skin(cast.childSkin, .base)), shade = ArtPaint.solid(.skin(cast.childSkin, .shade))
        var parts: [ArtNode] = [
            .shape("nose", .ellipse, 7, 6, skin, x: -radius, y: 4),
            .shape("skull", .circle, radius * 2, radius * 2, skin),
            .shape("blush", .ellipse, 8, 6, .solid(.ink(.blush, 0.6)), x: -10, y: 8),
            .shape("eye", .ellipseArc(start: 0, end: 0.5), 8, 6, .stroke(.ink(.ink), ArtStroke(width: 2, cap: .round)),
                   x: -12, y: -2),
            .shape("mouth", .ellipse, 4, 3, .solid(.ink(.ink, 0.6)), x: -17, y: 11)
        ]
        if let hair = hair(cast) { parts.append(hair) }
        parts.append(.shape("ear", .ellipse, 8, 10, shade, x: 4, y: 4))
        return .group("head", parts, rotation: .degrees(90))
    }

    /// The child's own, a little further back than from the front.
    private static func hair(_ cast: SwampCast) -> ArtNode? {
        var hair = SwampBabyArt.ownHead(cast).first { $0.part == "hair" }?.placed("hair")
        hair?.rotation = .degrees(18)
        return hair
    }
}

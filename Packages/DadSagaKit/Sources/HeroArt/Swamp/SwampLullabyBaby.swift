import DesignSystem

/// The baby of the wordless Swamp, from the middle of its head, at any turn between facing us and lying on its back. Its
/// head is in `SwampLullabyBaby+Head.swift`.
struct SwampLullabyBaby {
    typealias Turn = SwampTurn

    /// How far its face turns up as it lies on its back: all of it stays in sight.
    static let upward = 63.0
    private static let suit = ArtPaint.gradient(.clothes(.baby, .base), .clothes(.baby, .shade))
    private static let sleeve = ArtPaint.solid(.clothes(.baby, .shade))

    let cast: SwampCast
    let scene: SwampLullaby
    let lying: SwampLullabyArt.Lying

    var node: ArtNode {
        let place = SwampLullabyArt.centred(lying.head), scale = SwampLullabyArt.babyScale
        return .group("baby", body + [head], x: place.x, y: place.y, rotation: .degrees(lying.turn),
                      scale: ArtScale(x: scale, y: scale))
    }

    /// 0 facing us, 90 facing up as it lies on its back.
    var yaw: Double { lying.yaw }
    /// How far it is on its back, 0 to 1.
    private var flat: Double { min(1, yaw / Self.upward) }
    private var back: Double { -6.5 * flat }

    private var body: [ArtNode] {
        let facing = Turn.cosine(yaw)
        return leg("far", 1) + arm("far", 1) + [
            .shape("torso", .roundedRectangle(cornerRadius: 15), 34 - 2 * flat + scene.breath * 0.9, 38, Self.suit,
                   x: back, y: 26),
            ArtNode(
                part: "star", content: .symbol("star.fill", pointSize: 10, color: .ink(.highlight, 0.85)),
                scale: ArtScale(x: max(0.05, facing), y: 1), offset: ArtVector(x: back + 15 * Turn.sine(yaw), y: 25),
                opacity: max(0, min(1, facing * 3))
            )
        ] + leg("near", -1) + arm("near", -1)
    }

    private func leg(_ name: String, _ side: Double) -> [ArtNode] {
        let beat = GameMotion.wave(scene.wave + (side < 0 ? 0 : 0.45)) * scene.kick
        let hip = ArtVector(x: side * 7 * (1 - flat) + back, y: 38)
        let knee = Turn.mix(
            ArtVector(x: side * 12, y: 49 - beat * 2), ArtVector(x: 9 + side * 2 + beat * 5, y: 50 - beat * 3), flat
        )
        let foot = Turn.mix(
            ArtVector(x: side * 9 + beat * 2, y: 61 - beat * 4),
            ArtVector(x: -14 + side * 2 + max(0, beat) * 18, y: 62 + beat * 2), flat
        )
        let paint = side < 0 ? Self.suit : Self.sleeve
        return [
            .limb("thigh.\(name)", from: hip, to: knee, width: 14, paint),
            .limb("shin.\(name)", from: knee, to: foot, width: 12, paint),
            .shape("foot.\(name)", .circle, 12.5, 12.5, Self.sleeve, x: foot.x, y: foot.y)
        ]
    }

    private func arm(_ name: String, _ side: Double) -> [ArtNode] {
        let lively = scene.kick
        let beat = GameMotion.wave(scene.wave * 0.8 + (side < 0 ? 0.3 : 0)) * lively
        let shoulder = ArtVector(x: 15 * Turn.sine(side * 90 + yaw) + back * 0.5, y: 18)
        let raised = side < 0
            ? Turn.mix(ArtVector(x: -20 + beat * 2, y: 5 + beat * 5), ArtVector(x: 25 + beat * 4, y: 18 + beat * 6), flat)
            : ArtVector(x: 27 + beat * 3, y: 8 + beat * 6)
        let rest = side < 0 ? ArtVector(x: -1 + back * 0.4, y: 31) : ArtVector(x: 10, y: 29)
        let hand = Turn.mix(rest, raised, min(1, lively * 1.15))
        return [
            .limb("arm.\(name)", from: shoulder, to: hand, width: 9.5, Self.sleeve),
            .shape("hand.\(name)", .circle, 9.5, 9.5, .solid(.skin(cast.childSkin, .base)), x: hand.x, y: hand.y)
        ]
    }
}

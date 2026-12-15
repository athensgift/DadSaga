import Foundation

/// The dad as a description (ADR-0093): pure builders, one per part, in the figure's design canvas. Parts are placed
/// from the canvas centre and listed back to front. The parts' builders are in the files of the views they replaced:
/// `HeroBodyParts.swift`, `HeroOutfits.swift`, `HeroGear.swift`, `HeroItems.swift` and `HeroItemArt.swift`.
///
/// Where SwiftUI's layout placed a part (a stack, an overlay's alignment, an anchor), the number it gave is written
/// out, with a comment giving the frame it comes from.
enum HeroFigureArt {
    static let canvas = ArtSize(width: 110, height: 160)
    /// Between the bottom of the canvas and the ground the dad stands on.
    static let groundInset: Double = 11

    // The figure's inputs, as the golden records them.
    // swiftlint:disable:next function_parameter_count
    static func figure(
        style: HeroAvatar.Style, skin: AvatarSkin, features: HeroFeatures, equipment: HeroEquipment, pose: HeroPose,
        isCheering: Bool
    ) -> ArtNode {
        // Super Dad hovers above the ground instead of standing on it.
        let hover = style == .hero ? pose.bob - 6 : 0
        let shadow = ArtNode.shape(
            "shadow", .ellipse, isCheering || style == .hero ? 42 : 58, 10, .solid(.ink(.ink, 0.15)), y: 69
        )
        let body = ArtNode.group(
            "body",
            [
                backGear(style: style, sway: pose.sway),
                legs(style: style),
                torso(style: style, breath: pose.breath, skin: skin),
                equipment.item(in: .hip).map { hipItem($0, glow: pose.glow) },
                medals(count: equipment.medals),
                arm(
                    style: style, isRight: false, angle: isCheering ? 150 : 8 + pose.sway, sway: pose.sway,
                    equipment: equipment, skin: skin
                ),
                arm(
                    style: style, isRight: true, angle: rightArmAngle(style: style, pose: pose, isCheering: isCheering),
                    sway: pose.sway, equipment: equipment, skin: skin
                ),
                equipment.item(in: .shoulder).map { shoulderItem($0, glow: pose.glow) }
            ].compactMap { $0 } + quiffEdge(style: style, pose: pose, features: features) + [
                head(pose: pose, isCheering: isCheering, glasses: style.wornGlasses(features.glasses),
                     features: features, skin: skin, hatEdge: style.hatEdge)
            ] + headgear(style: style, pose: pose, features: features),
            y: 12 + pose.bob + hover + (isCheering ? -18 : 0)
        )
        return .group("figure", [shadow, equipment.item(in: .ground).map { groundItem($0, glow: pose.glow) }, body]
            .compactMap { $0 })
    }

    private static func rightArmAngle(style: HeroAvatar.Style, pose: HeroPose, isCheering: Bool) -> Double {
        switch style {
        case .hero: isCheering ? -150 : -12
        case .strong: -12 - 45 * pose.pump
        default: -12
        }
    }
}

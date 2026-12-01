import Foundation

/// A colour of the drawing, by reference: the renderer resolves it in the current appearance (ADR-0093 §3).
struct ArtColor: Equatable, Sendable {
    enum Ref: Equatable, Sendable {
        case ink(HeroInk)
        case skin(AvatarSkin, AvatarSkin.Part)
        case hair(HeroFeatures.HairColor)
        /// The steam over a hot drink.
        case textSecondary
    }

    var ref: Ref
    var opacity: Double = 1

    static func ink(_ ink: HeroInk, _ opacity: Double = 1) -> ArtColor { ArtColor(ref: .ink(ink), opacity: opacity) }

    static func skin(_ skin: AvatarSkin, _ part: AvatarSkin.Part) -> ArtColor { ArtColor(ref: .skin(skin, part)) }

    static func hair(_ color: HeroFeatures.HairColor, _ opacity: Double = 1) -> ArtColor {
        ArtColor(ref: .hair(color), opacity: opacity)
    }

    static func textSecondary(_ opacity: Double) -> ArtColor { ArtColor(ref: .textSecondary, opacity: opacity) }
}

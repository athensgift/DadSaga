import DesignSystem
import SwiftUI

/// Skin tones for every avatar (dad and children), light to deep: the same five-step scale emoji use.
/// HeroArt's own colours, recorded in `contract/hero-art/palette.json` (ADR-0093 §3).
public enum AvatarSkin: CaseIterable, Sendable {
    case light, mediumLight, medium, mediumDark, dark

    /// The face and hands, or the ears, nose and neck.
    enum Part: String, CaseIterable, Sendable { case base, shade }

    var basePair: ColorPair {
        switch self {
        case .light: ColorPair(light: 0xF7DCC4, dark: 0xF7DCC4)
        case .mediumLight: ColorPair(light: 0xF2C9A0, dark: 0xF2C9A0)
        case .medium: ColorPair(light: 0xDBA77E, dark: 0xDBA77E)
        case .mediumDark: ColorPair(light: 0xA9714A, dark: 0xA9714A)
        case .dark: ColorPair(light: 0x6B4431, dark: 0x6B4431)
        }
    }

    var shadePair: ColorPair {
        switch self {
        case .light: ColorPair(light: 0xE8C0A0, dark: 0xE8C0A0)
        case .mediumLight: ColorPair(light: 0xDFAE84, dark: 0xDFAE84)
        case .medium: ColorPair(light: 0xC48C62, dark: 0xC48C62)
        case .mediumDark: ColorPair(light: 0x8E5A37, dark: 0x8E5A37)
        case .dark: ColorPair(light: 0x543322, dark: 0x543322)
        }
    }

    func pair(_ part: Part) -> ColorPair {
        switch part {
        case .base: basePair
        case .shade: shadePair
        }
    }

    public var base: Color { color(.base) }

    /// Ears, nose and neck.
    var shade: Color { color(.shade) }

    /// The hair colour that comes with this tone: the children's, and a `HeroAvatar` drawn without features
    /// (ADR-0044).
    var naturalHair: HeroFeatures.HairColor {
        switch self {
        case .light, .mediumLight, .medium: .brown
        case .mediumDark, .dark: .black
        }
    }

    /// Hair and brows of the children.
    var hair: Color { naturalHair.color }

    private static let colors: [AvatarSkin: [Part: Color]] = Dictionary(uniqueKeysWithValues: allCases.map { skin in
        (skin, Dictionary(uniqueKeysWithValues: Part.allCases.map { part in (part, Color(skin.pair(part))) }))
    })

    /// Made once per tone and part, so a frame's colour compares equal to the last.
    func color(_ part: Part) -> Color {
        Self.colors[self]?[part] ?? Color(pair(part))
    }
}

extension EnvironmentValues {
    /// Set by each child avatar for the parts it draws, until the children are a description too (2.4c).
    @Entry var avatarSkin: AvatarSkin = .mediumLight
}

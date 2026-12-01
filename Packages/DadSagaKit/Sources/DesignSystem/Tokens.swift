import SwiftUI

#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

/// Colour tokens. Always use these instead of raw colours so light/dark stay consistent.
/// Backgrounds and primary text use the system's semantic colours, so they follow light/dark mode, Increase Contrast
/// and the Liquid Glass material the way Apple's own apps do (ADR-0011). Secondary text has its own values, since the
/// system's is below AA in light mode (ADR-0033).
public enum DSColor {
    #if canImport(UIKit)
    public static let background = Color(uiColor: .systemGroupedBackground)
    public static let surface = Color(uiColor: .secondarySystemGroupedBackground)
    public static let textPrimary = Color(uiColor: .label)
    /// Not the system's `secondaryLabel`: in light mode that is 3.3:1 on the background, below AA (ADR-0033).
    public static let textSecondary = Color(DSText.secondary, increasedContrast: DSText.secondaryIncreased)
    #else
    public static let background = Color(nsColor: .windowBackgroundColor)
    public static let surface = Color(nsColor: .controlBackgroundColor)
    public static let textPrimary = Color(nsColor: .labelColor)
    public static let textSecondary = Color(nsColor: .secondaryLabelColor)
    #endif
    // MARK: Tints (values and the contrast rule in `DSTint`)

    /// Primary action colour.
    public static let accent = Color(DSTint.accent)
    /// XP bars and progress.
    public static let xp = Color(DSTint.xp)
    /// "Legendary moments" (firsts) and badges.
    public static let legendary = Color(DSTint.legendary)
    /// Boss fights.
    public static let boss = Color(DSTint.boss)
    /// Symbols and text on a tint fill: white on the deep light-mode tints, ink on the bright dark-mode ones.
    /// For a button's label, use `onTintLabel()`, which leaves a disabled button to the system.
    public static let onTint = Color(DSTint.onTint)

    /// Behind a label that lies on a photo, and the label itself: the same in light and dark, as the photo is.
    public static let photoLabelGround = Color(rgb: DSPhotoLabel.ground).opacity(DSPhotoLabel.groundOpacity)
    public static let onPhoto = Color(rgb: DSPhotoLabel.text)

    // MARK: Hero avatar palette (values in `DSHeroInk`)
    /// Gold: crowns, stars, buckles.
    public static let heroGold = Color(DSHeroInk.gold)
    /// Orange: capes and flames.
    public static let heroOrange = Color(DSHeroInk.orange)
    /// Blue: shields and cloth.
    public static let heroBlue = Color(DSHeroInk.blue)
    public static let heroBeard = Color(DSHeroInk.beard)
    /// Eyes and other fine dark details.
    public static let heroInk = Color(DSHeroInk.ink)
    public static let heroHighlight = Color(DSHeroInk.highlight)
    /// Trousers, boots and belt.
    public static let heroCloth = Color(DSHeroInk.cloth)
    public static let heroSteel = Color(DSHeroInk.steel)
    public static let heroWood = Color(DSHeroInk.wood)
    public static let heroPurple = Color(DSHeroInk.purple)
    public static let heroGreen = Color(DSHeroInk.green)
    public static let heroTeal = Color(DSHeroInk.teal)
    public static let heroTealShade = Color(DSHeroInk.tealShade)
    public static let heroChef = Color(DSHeroInk.chef)
    public static let heroChefShade = Color(DSHeroInk.chefShade)
    public static let heroBlush = Color(DSHeroInk.blush)
    public static let heroSteelShade = Color(DSHeroInk.steelShade)
    public static let heroLeather = Color(DSHeroInk.leather)
    public static let heroNavyShade = Color(DSHeroInk.navyShade)
    public static let heroPurpleShade = Color(DSHeroInk.purpleShade)
    public static let heroGreenShade = Color(DSHeroInk.greenShade)
    public static let heroCapeShade = Color(DSHeroInk.capeShade)
}

/// The hero's own colours, apart from the tints, so making the interface readable never repaints the hero.
/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
package enum DSHeroInk {
    package static let gold = ColorPair(light: 0xD99A00, dark: 0xFBBF24)
    package static let orange = ColorPair(light: 0xC2410C, dark: 0xFB923C)
    package static let blue = ColorPair(light: 0x3B5BDB, dark: 0x7C93F5)
    package static let beard = ColorPair(light: 0x5B3A29, dark: 0x7A5238)
    package static let ink = ColorPair(light: 0x1D1B26, dark: 0x1D1B26)
    package static let highlight = ColorPair(light: 0xFFFFFF, dark: 0xFFFFFF)
    package static let cloth = ColorPair(light: 0x2E3142, dark: 0x4A4E63)
    package static let steel = ColorPair(light: 0xA9B4C2, dark: 0xC5CEDA)
    package static let wood = ColorPair(light: 0x8B5E3C, dark: 0xA9764D)
    package static let purple = ColorPair(light: 0x7B3FE4, dark: 0xA78BFA)
    package static let green = ColorPair(light: 0x2F7D4F, dark: 0x3FA56B)
    package static let teal = ColorPair(light: 0x0E9AA7, dark: 0x2CC4D1)
    package static let tealShade = ColorPair(light: 0x0A6C75, dark: 0x1593A0)
    package static let chef = ColorPair(light: 0xFFFFFF, dark: 0xF3F0EA)
    package static let chefShade = ColorPair(light: 0xD5CFC2, dark: 0xB9B3A6)
    package static let blush = ColorPair(light: 0xE8907A, dark: 0xE8907A)
    package static let steelShade = ColorPair(light: 0x7C8796, dark: 0x8E99A8)
    package static let leather = ColorPair(light: 0x6B4423, dark: 0x8A5A30)
    package static let navyShade = ColorPair(light: 0x2A429F, dark: 0x5870D0)
    package static let purpleShade = ColorPair(light: 0x5527A8, dark: 0x7C5CD6)
    package static let greenShade = ColorPair(light: 0x1F5A37, dark: 0x2C7A4C)
    package static let capeShade = ColorPair(light: 0x8F2F08, dark: 0xC96A2A)
}

/// What `systemGroupedBackground` and `secondarySystemGroupedBackground` draw in standard contrast. iOS draws the
/// system's own colours; Android draws these, and the contrast tests measure both against them (ADR-0086).
/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
package enum DSGround {
    package static let background = ColorPair(light: 0xF2F2F7, dark: 0x000000)
    package static let surface = ColorPair(light: 0xFFFFFF, dark: 0x1C1C1E)
}

/// A label on a photo: its ground and its text, the same in light and dark, as the photo is. The label reaches AA on
/// its ground over a white photo (`DSTextContrastTests`).
/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
package enum DSPhotoLabel {
    package static let ground: UInt32 = 0x000000
    package static let groundOpacity = 0.6
    package static let text: UInt32 = 0xFFFFFF
}

/// Text colours as numbers. Secondary text is opaque so its contrast can be measured: 4.5:1 or more on the background
/// and the surface in both modes (`DSTextContrastTests`), and closer to the primary text when Increase Contrast is on
/// (ADR-0033).
/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
package enum DSText {
    /// What `label` draws: iOS draws the system's own colour, Android draws this one (ADR-0086).
    package static let primary = ColorPair(light: 0x000000, dark: 0xFFFFFF)
    package static let secondary = ColorPair(light: 0x58585D, dark: 0x98989F)
    package static let secondaryIncreased = ColorPair(light: 0x48484A, dark: 0xC7C7CC)
}

/// A colour's light- and dark-mode values, kept as numbers so tests can measure contrast.
package struct ColorPair: Hashable, Sendable {
    package let light: UInt32
    package let dark: UInt32

    /// Public to the package, so HeroArt's own art colours are pairs too (ADR-0093 §3).
    package init(light: UInt32, dark: UInt32) {
        self.light = light
        self.dark = dark
    }
}

/// The interface tints. Each one is text, a fill and the ground for `onTint`, so in each mode it reaches 4.5:1
/// (WCAG AA for small text) on the background and the surface, on its own 15% wash over either, and under `onTint`
/// (ADR-0032). `DSTintContrastTests` checks this for every tint.
/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
package enum DSTint {
    /// Also the app's tint, so the system draws its own white symbols on it, e.g. the toolbar's ✓: those need 3:1.
    package static let accent = ColorPair(light: 0x3755CD, dark: 0x6F90F5)
    package static let xp = ColorPair(light: 0x046C4E, dark: 0x34D399)
    package static let legendary = ColorPair(light: 0x875700, dark: 0xFBBF24)
    package static let boss = ColorPair(light: 0xAD3709, dark: 0xFB923C)
    package static let onTint = ColorPair(light: 0xFFFFFF, dark: 0x1D1B26)
    /// Every tint the rule applies to.
    package static let all: [ColorPair] = [accent, xp, legendary, boss]
    /// How strongly a tint washes the ground behind its own text, as in the reward pill.
    package static let washOpacity = 0.15
    /// How strongly a tint draws, on its own wash, a shape it hasn't coloured in yet, as the part of a skill's symbol
    /// above its level (ADR-0059 §2). Half: the whole shape still shows on the wash, and the tint itself stands out
    /// from it, each at 2:1 or more in both modes. Neither can reach 3:1 without the other falling under 2:1.
    package static let ghostOpacity = 0.5
}

/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
public enum DSSpacing {
    /// The least space: inside a small badge, or the ring between a swatch and its selection outline.
    public static let xxs: CGFloat = 3
    public static let xs: CGFloat = 4
    public static let s: CGFloat = 8
    public static let m: CGFloat = 16
    public static let l: CGFloat = 24
    public static let xl: CGFloat = 32
}

/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
public enum DSRadius {
    /// Cards and grouped panels. Always draw with `style: .continuous`.
    public static let card: CGFloat = 22
    /// Small icon tiles inside cards: concentric with `card` at `DSSpacing.m` inset.
    public static let tile: CGFloat = 10
}

/// Text styles. System text styles so Dynamic Type works everywhere; rounded only for display text.
/// Each one's style, design and weight are in `DSFontSpecs`.
public enum DSFont {
    public static let largeTitle = DSFontSpecs.largeTitle.font
    public static let title = DSFontSpecs.title.font
    public static let headline = DSFontSpecs.headline.font
    public static let body = DSFontSpecs.body.font
    public static let subheadline = DSFontSpecs.subheadline.font
    public static let caption = DSFontSpecs.caption.font
    /// A standalone symbol button or badge, e.g. remove or selected.
    public static let symbol = DSFontSpecs.symbol.font
    /// A symbol inside a tile or row, e.g. a lock or a placeholder star.
    public static let tileSymbol = DSFontSpecs.tileSymbol.font
    public static let smallSymbol = DSFontSpecs.smallSymbol.font
    /// The symbol and number of a small badge on a photo.
    public static let badge = DSFontSpecs.badge.font
    /// A large emoji used as a picture.
    public static let emoji = DSFontSpecs.emoji.font
}

/// A text style as values, so the contract can export it: a system text style, with the system's own design and
/// weight where these are nil.
package struct DSFontSpec: Sendable {
    package let style: Font.TextStyle
    package let design: Font.Design?
    package let weight: Font.Weight?

    package init(_ style: Font.TextStyle, design: Font.Design? = nil, weight: Font.Weight? = nil) {
        self.style = style
        self.design = design
        self.weight = weight
    }

    package var font: Font {
        .system(style, design: design, weight: weight)
    }
}

/// `DSFont`'s values.
/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
package enum DSFontSpecs {
    package static let largeTitle = DSFontSpec(.largeTitle, design: .rounded, weight: .bold)
    package static let title = DSFontSpec(.title2, design: .rounded, weight: .bold)
    package static let headline = DSFontSpec(.headline)
    package static let body = DSFontSpec(.body)
    package static let subheadline = DSFontSpec(.subheadline)
    package static let caption = DSFontSpec(.caption, weight: .medium)
    package static let symbol = DSFontSpec(.title3)
    package static let tileSymbol = DSFontSpec(.body, weight: .semibold)
    package static let smallSymbol = DSFontSpec(.subheadline, weight: .semibold)
    package static let badge = DSFontSpec(.caption2, weight: .semibold)
    package static let emoji = DSFontSpec(.title)
}

extension Color {
    package init(_ pair: ColorPair) {
        self.init(light: pair.light, dark: pair.dark)
    }

    /// A fixed colour from a 0xRRGGBB value: the same in light and dark mode.
    package init(rgb: UInt32) {
        self.init(
            .sRGB,
            red: Double((rgb >> 16) & 0xFF) / 255,
            green: Double((rgb >> 8) & 0xFF) / 255,
            blue: Double(rgb & 0xFF) / 255
        )
    }

    /// A colour with its own values for when Increase Contrast is on.
    package init(_ pair: ColorPair, increasedContrast: ColorPair) {
        #if canImport(UIKit)
        self.init(uiColor: UIColor { traits in
            let values = traits.accessibilityContrast == .high ? increasedContrast : pair
            return UIColor(rgb: traits.userInterfaceStyle == .dark ? values.dark : values.light)
        })
        #elseif canImport(AppKit)
        // macOS draws only previews and the launch-image tool, which never turn on Increase Contrast.
        self.init(pair)
        #endif
    }

    /// A colour that adapts to light/dark mode, from 0xRRGGBB values.
    package init(light: UInt32, dark: UInt32) {
        #if canImport(UIKit)
        self.init(uiColor: UIColor { traits in
            UIColor(rgb: traits.userInterfaceStyle == .dark ? dark : light)
        })
        #elseif canImport(AppKit)
        self.init(nsColor: NSColor(name: nil) { appearance in
            let isDark = appearance.bestMatch(from: [.darkAqua, .aqua]) == .darkAqua
            return NSColor(rgb: isDark ? dark : light)
        })
        #endif
    }
}

#if canImport(UIKit)
private extension UIColor {
    convenience init(rgb: UInt32) {
        self.init(
            red: CGFloat((rgb >> 16) & 0xFF) / 255,
            green: CGFloat((rgb >> 8) & 0xFF) / 255,
            blue: CGFloat(rgb & 0xFF) / 255,
            alpha: 1
        )
    }
}
#elseif canImport(AppKit)
private extension NSColor {
    convenience init(rgb: UInt32) {
        self.init(
            srgbRed: CGFloat((rgb >> 16) & 0xFF) / 255,
            green: CGFloat((rgb >> 8) & 0xFF) / 255,
            blue: CGFloat(rgb & 0xFF) / 255,
            alpha: 1
        )
    }
}
#endif

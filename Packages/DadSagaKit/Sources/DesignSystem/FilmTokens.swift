import SwiftUI

/// Tokens for the saga film's cards (ADR-0037 §2). A film is a fixed dark canvas, not a screen: its colours never
/// follow light or dark mode, and its type and spacing are sized from the frame, never from Dynamic Type.
public enum DSFilm {
    // MARK: Colours (values and the contrast rule in `DSFilmInk`)

    /// What a card of words is drawn on.
    public static let ground = Color(rgb: DSFilmInk.ground)
    public static let text = Color(rgb: DSFilmInk.text)
    public static let secondaryText = Color(rgb: DSFilmInk.secondaryText)
    /// Firsts.
    public static let legendary = Color(rgb: DSFilmInk.legendary)
    /// Bosses and their badges.
    public static let boss = Color(rgb: DSFilmInk.boss)
    /// Darkens a photo under a card's words, enough to keep them readable on any photo.
    public static let scrim = Color(rgb: DSFilmInk.scrim).opacity(DSFilmInk.scrimOpacity)
    /// A soft edge behind words on a photo.
    public static let shadow = Color(rgb: DSFilmInk.scrim).opacity(DSFilmInk.shadowOpacity)

    // MARK: Type, from the frame's shorter side in pixels

    public static func title(_ shortSide: CGFloat) -> Font {
        .system(size: shortSide * DSFilmLayout.titleSize, weight: .bold, design: .rounded)
    }

    public static func headline(_ shortSide: CGFloat) -> Font {
        .system(size: shortSide * DSFilmLayout.headlineSize, weight: .semibold, design: .rounded)
    }

    public static func body(_ shortSide: CGFloat) -> Font {
        .system(size: shortSide * DSFilmLayout.bodySize)
    }

    public static func caption(_ shortSide: CGFloat) -> Font {
        .system(size: shortSide * DSFilmLayout.captionSize, weight: .medium)
    }

    /// An emoji or a symbol used as the card's picture.
    public static func emoji(_ shortSide: CGFloat) -> Font {
        .system(size: shortSide * DSFilmLayout.emojiSize)
    }

    // MARK: Layout

    /// The film's unit of space; cards use whole multiples of it.
    public static func spacing(_ shortSide: CGFloat) -> CGFloat {
        shortSide * DSFilmLayout.spacing
    }

    /// What a card keeps clear around its words. A vertical film leaves room for what social apps draw over its top
    /// and bottom; a wide one is only kept off the edges.
    public static func margins(width: CGFloat, height: CGFloat) -> EdgeInsets {
        if height > width {
            EdgeInsets(
                top: height * DSFilmLayout.tallTop, leading: width * DSFilmLayout.tallSide,
                bottom: height * DSFilmLayout.tallBottom, trailing: width * DSFilmLayout.tallSide
            )
        } else {
            EdgeInsets(
                top: height * DSFilmLayout.wideMargin, leading: width * DSFilmLayout.wideMargin,
                bottom: height * DSFilmLayout.wideMargin, trailing: width * DSFilmLayout.wideMargin
            )
        }
    }
}

/// The film's colours as numbers, so tests can measure them: every text colour reaches 4.5:1 on the ground, and the
/// text reaches it on the scrim over a white photo (`DSFilmContrastTests`).
///
/// The film is put together with Core Image, which mixes light, not sRGB values: a scrim of opacity `a` lets
/// `1 − a` of a photo's light through. That is brighter than the same opacity looks on a screen, so the scrim is
/// stronger than a screen's would be.
/// Exported to `contract/design-tokens.json` by `DesignTokensContract`; a new token gets its line there (ADR-0086).
package enum DSFilmInk {
    package static let ground: UInt32 = 0x14131C
    package static let text: UInt32 = 0xFFFFFF
    package static let secondaryText: UInt32 = 0xB9B7C6
    package static let legendary: UInt32 = 0xFBBF24
    package static let boss: UInt32 = 0xFB923C
    package static let scrim: UInt32 = 0x000000
    package static let scrimOpacity = 0.84
    /// How strongly `DSFilm.shadow` darkens behind words on a photo.
    package static let shadowOpacity = 0.5
}

/// `DSFilm`'s type and layout as parts of the frame, recorded for Android in `design-tokens.json` (ADR-0086 §3): type
/// and spacing of the frame's shorter side, margins of its height (top, bottom) or width (sides).
package enum DSFilmLayout {
    package static let titleSize = 0.085
    package static let headlineSize = 0.052
    package static let bodySize = 0.043
    package static let captionSize = 0.034
    package static let emojiSize = 0.16
    package static let spacing = 0.02
    /// A vertical film's margins.
    package static let tallTop = 0.12
    package static let tallSide = 0.07
    package static let tallBottom = 0.18
    /// A wide film's margin on every side.
    package static let wideMargin = 0.06
}

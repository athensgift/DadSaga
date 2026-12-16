import DesignSystem
import SwiftUI

/// The Harbour at dusk. Fixed colours: it is always dusk there, whatever the phone's appearance (ADR-0133 §4). Nothing is
/// read against them: text has its own ground.
enum HarbourPalette {
    static let sky = [0x1B2150, 0x3F3578, 0x8A4B86, 0xD9737C, 0xF6A96C].map { Color(rgb: $0) }
    static let skyMisty = [0x2A2F55, 0x4B466F, 0x7B6284, 0xA98796, 0xC6A6A0].map { Color(rgb: $0) }
    static let cloud = Color(rgb: 0xF3A08C)
    static let cloudShade = Color(rgb: 0x6D4583)
    static let afterglow = Color(rgb: 0xFFD08A)
    static let hillFar = Color(rgb: 0x6A4A7C)
    static let hillNear = Color(rgb: 0x473A6B)
    static let seaTop = Color(rgb: 0xA6647F)
    static let seaMiddle = Color(rgb: 0x4A4780)
    static let seaDeep = Color(rgb: 0x1A2450)
    static let glint = Color(rgb: 0xFFC79A)
    static let mist = Color(rgb: 0xD9CBDD)

    static let rock = Color(rgb: 0x3A3158)
    static let rockLight = Color(rgb: 0x54477A)
    static let tower = Color(rgb: 0xF1E6EA)
    static let towerShade = Color(rgb: 0xB9A6C4)
    static let towerBand = Color(rgb: 0xC64A55)
    static let towerBandShade = Color(rgb: 0x8C3350)
    static let beam = Color(rgb: 0xFFEFB8)

    static let plank = Color(rgb: 0x9A6A4B)
    static let plankShade = Color(rgb: 0x6F4636)
    static let beamWood = Color(rgb: 0x5A382F)
    static let pile = Color(rgb: 0x4A2E2C)
    static let pileCap = Color(rgb: 0xE9E2E6)
    /// The rope's two colours are the figure's too, where it passes through his hands (`HarbourDadArt`).
    static let rope = Color(rgb: 0xF2C9A0)
    static let ropeShade = Color(rgb: 0x8E6C3B)

    static let hull = Color(rgb: 0x2F8F9B)
    static let hullShade = Color(rgb: 0x1C5F70)
    static let hullInside = Color(rgb: 0x17404F)
    static let gunwale = Color(rgb: 0xF3E3C2)
    static let crate = Color(rgb: 0xD8AC72)
    static let crateShade = Color(rgb: 0xA87B49)
    static let crateInside = Color(rgb: 0x54371F)
    static let straw = Color(rgb: 0xF0D589)
    static let sail = Color(rgb: 0xF7EEDD)
    static let sailShade = Color(rgb: 0xD9C7C0)
    static let red = Color(rgb: 0xD9525A)
    static let redShade = Color(rgb: 0x9C3346)
    static let yellow = Color(rgb: 0xF6C544)
    static let yellowShade = Color(rgb: 0xC98F2B)
    static let ink = Color(rgb: 0x1D1B26)

    static let feather = Color(rgb: 0xF8F6FA)
    static let featherShade = Color(rgb: 0xD5D0E0)
    static let wing = Color(rgb: 0x8E95B0)
    static let wingTip = Color(rgb: 0x3B3C55)
    static let beak = Color(rgb: 0xF7B23B)
    static let beakSpot = Color(rgb: 0xD9525A)
    static let leg = Color(rgb: 0xEE9A55)

    static let nest = Color(rgb: 0xB9D8E8)
    static let nestShade = Color(rgb: 0x86AFC9)
    static let nestInside = Color(rgb: 0xE9F3F8)
}

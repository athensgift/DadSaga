import DesignSystem
import SwiftUI

/// The colours of what stands in more than one world's game: wood, linen and lamplight. Fixed, as each game's place has
/// its own hour whatever the phone's appearance (ADR-0133 §4). Nothing is read against them.
enum GamePalette {
    static let woodLight = Color(rgb: 0xD9A878)
    static let wood = Color(rgb: 0xA9764D)
    static let woodShade = Color(rgb: 0x8B5E3C)
    static let plankLine = Color(rgb: 0x3F2818)
    static let sheet = Color(rgb: 0xF7FAFF)
    static let sheetShade = Color(rgb: 0xDCE6F2)
    static let mattress = Color(rgb: 0xB9C6D8)
    static let glow = Color(rgb: 0xFFC861)
    static let lampGlass = Color(rgb: 0xFFF3C8)
    static let lampGlassUnlit = Color(rgb: 0x59618A)
}

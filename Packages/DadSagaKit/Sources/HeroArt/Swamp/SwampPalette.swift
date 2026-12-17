import DesignSystem
import SwiftUI

/// The Swamp at night. Fixed colours: it is always night there, whatever the phone's appearance (ADR-0133 §4). Nothing
/// is read against them: text has its own ground.
enum SwampPalette {
    static let skyTop = Color(rgb: 0x0D1533)
    static let skyTopClear = Color(rgb: 0x101B45)
    static let moon = Color(rgb: 0xFFF3C8)
    static let crater = Color(rgb: 0xE8D79C)
    static let waterTop = Color(rgb: 0x2C6B6B)
    static let waterDeep = Color(rgb: 0x123038)
    static let willow = [Color(rgb: 0x18343C), Color(rgb: 0x214A48), Color(rgb: 0x2C5F55)]
    static let mist = Color(rgb: 0xC9DCE0)
    static let firefly = Color(rgb: 0xFFF19A)

    static let reed = Color(rgb: 0x2F5D46)
    static let cattail = Color(rgb: 0x7A5230)
    static let lily = Color(rgb: 0x2F7D4F)
    static let frogShade = Color(rgb: 0x2C7A4C)
    static let throat = Color(rgb: 0xB8E6A0)
    static let ink = Color(rgb: 0x1D1B26)

    static let woodDeep = Color(rgb: 0x5C3B24)
    static let rug = Color(rgb: 0x7B3FE4)
    static let rugLine = Color(rgb: 0xA78BFA)
}

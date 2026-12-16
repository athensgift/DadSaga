import DesignSystem
import SwiftUI

/// The Swamp at night. Fixed colours: it is always night there, whatever the phone's appearance (ADR-0133 §4). Nothing
/// is read against them: text has its own ground.
enum SwampPalette {
    static let skyTop = Color(rgb: 0x0D1533)
    static let skyTopClear = Color(rgb: 0x101B45)
    static let skyMiddle = Color(rgb: 0x1D3355)
    static let skyMiddleClear = Color(rgb: 0x27477A)
    static let skyLow = Color(rgb: 0x2B5A60)
    static let skyLowClear = Color(rgb: 0x3C7A7C)
    static let moon = Color(rgb: 0xFFF3C8)
    static let crater = Color(rgb: 0xE8D79C)
    static let hillFar = Color(rgb: 0x1F4650)
    static let hillNear = Color(rgb: 0x183A42)
    static let waterTop = Color(rgb: 0x2C6B6B)
    static let waterDeep = Color(rgb: 0x123038)
    static let willow = [Color(rgb: 0x18343C), Color(rgb: 0x214A48), Color(rgb: 0x2C5F55)]
    static let mist = Color(rgb: 0xC9DCE0)
    static let firefly = Color(rgb: 0xFFF19A)
    static let cry = Color(rgb: 0xBFE3F2)

    static let reed = Color(rgb: 0x2F5D46)
    static let cattail = Color(rgb: 0x7A5230)
    static let lily = Color(rgb: 0x2F7D4F)
    static let blossom = Color(rgb: 0xF3B6D0)
    static let frog = Color(rgb: 0x3FA56B)
    static let frogShade = Color(rgb: 0x2C7A4C)
    static let throat = Color(rgb: 0xB8E6A0)
    static let ink = Color(rgb: 0x1D1B26)

    static let woodDeep = Color(rgb: 0x5C3B24)
    static let blanket = Color(rgb: 0x4C63B8)
    static let blanketShade = Color(rgb: 0x2E3F86)
    static let rug = Color(rgb: 0x7B3FE4)
    static let rugLine = Color(rgb: 0xA78BFA)
    static let mat = Color(rgb: 0x9ED8CF)
    static let matEdge = Color(rgb: 0x6FB8AE)
}

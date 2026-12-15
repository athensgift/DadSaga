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
    static let glow = Color(rgb: 0xFFC861)
    static let cry = Color(rgb: 0xBFE3F2)

    static let reed = Color(rgb: 0x2F5D46)
    static let cattail = Color(rgb: 0x7A5230)
    static let lily = Color(rgb: 0x2F7D4F)
    static let blossom = Color(rgb: 0xF3B6D0)
    static let frog = Color(rgb: 0x3FA56B)
    static let frogShade = Color(rgb: 0x2C7A4C)
    static let throat = Color(rgb: 0xB8E6A0)
    static let ink = Color(rgb: 0x1D1B26)

    static let woodLight = Color(rgb: 0xD9A878)
    static let wood = Color(rgb: 0xA9764D)
    static let woodShade = Color(rgb: 0x8B5E3C)
    static let woodDeep = Color(rgb: 0x5C3B24)
    static let plankLine = Color(rgb: 0x3F2818)
    static let sheet = Color(rgb: 0xF7FAFF)
    static let sheetShade = Color(rgb: 0xDCE6F2)
    static let mattress = Color(rgb: 0xB9C6D8)
    static let blanket = Color(rgb: 0x4C63B8)
    static let blanketShade = Color(rgb: 0x2E3F86)
    static let rug = Color(rgb: 0x7B3FE4)
    static let rugLine = Color(rgb: 0xA78BFA)
    static let mat = Color(rgb: 0x9ED8CF)
    static let matEdge = Color(rgb: 0x6FB8AE)
}

/// How the scene moves with time. No sine: HeroArt's lint keeps them out (ADR-0093).
enum SwampMotion {
    /// A smooth wave from -1 to 1, once every turn.
    static func wave(_ turns: Double) -> Double {
        let place = turns - turns.rounded(.down)
        return place < 0.5 ? 16 * place * (0.5 - place) : -16 * (place - 0.5) * (1 - place)
    }

    /// 0 to 1, starting over every turn.
    static func cycle(_ turns: Double) -> Double { turns - turns.rounded(.down) }
}

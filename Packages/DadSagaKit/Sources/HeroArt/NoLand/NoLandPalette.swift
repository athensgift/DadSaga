import DesignSystem
import SwiftUI

/// The colours of a soft, grey, rainy noon (ADR-0143 §5). Fixed, whatever the phone's appearance. No dark sky: no thunder.
enum NoLandPalette {
    static let skyTop = Color(rgb: 0xB9C7D2)
    static let skyLow = Color(rgb: 0xDDE6EA)
    static let cloud = Color(rgb: 0xCBD6DE)
    static let hillFar = Color(rgb: 0xA9C0B4)
    static let hillNear = Color(rgb: 0x93B398)
    static let grassFar = Color(rgb: 0x8DB07C)
    static let grassNear = Color(rgb: 0x6F9A62)
    static let tuft = Color(rgb: 0x55824E)
    static let rain = Color(rgb: 0xF4F9FC)
    static let mud = Color(rgb: 0x8A6A4C)
    static let mudShade = Color(rgb: 0x6F5238)
    static let water = Color(rgb: 0x8FB6CB)
    static let waterLight = Color(rgb: 0xC9E0EA)
    static let waterShade = Color(rgb: 0x6F9BB4)
    static let fence = Color(rgb: 0xC9AE8C)
    static let fenceShade = Color(rgb: 0x9F8260)
}

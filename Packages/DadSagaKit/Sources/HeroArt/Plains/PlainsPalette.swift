import DesignSystem
import SwiftUI

/// The Plains early in the morning. Fixed colours: it is always daylight there, whatever the phone's appearance (ADR-0133
/// §4). Nothing is read against them: text has its own ground.
enum PlainsPalette {
    static let skyTop = Color(rgb: 0x9CCDEB)
    static let skyLow = Color(rgb: 0xFDF0D2)
    static let sun = Color(rgb: 0xFFF6D6)
    static let sunlight = Color(rgb: 0xFFE39A)
    static let cloud = Color(rgb: 0xFFFDF6)
    static let hillFar = Color(rgb: 0xC3DDC6)
    static let hillNear = Color(rgb: 0xA5CBA4)

    static let hedge = Color(rgb: 0x5E9A62)
    static let hedgeLight = Color(rgb: 0x78B074)
    static let hedgeShade = Color(rgb: 0x47804F)
    /// The bench's own: the hedge's greens, a little greyer, so that nothing points at it (ADR-0140 §1).
    static let bench = Color(rgb: 0x6C9468)
    static let benchShade = Color(rgb: 0x527952)
    static let benchEdge = Color(rgb: 0x3F6A48)

    static let lawnFar = Color(rgb: 0xB4D6AE)
    static let lawnNear = Color(rgb: 0x8FBF8A)
    static let dewy = [0xA9CFA4, 0x9BC597, 0xBCDDB6].map { Color(rgb: $0) }
    static let bare = [0x4E9247, 0x43843F, 0x5CA152].map { Color(rgb: $0) }
    /// The ground where the dew is gone.
    static let trodden = Color(rgb: 0x3F7D3E)
    static let dew = Color(rgb: 0xFFFFFF)

    static let blanket = Color(rgb: 0xE4574F)
    static let blanketShade = Color(rgb: 0xB93C3C)
    static let blanketLight = Color(rgb: 0xFFF1DC)
    static let shade = Color(rgb: 0x1E3F26)
}

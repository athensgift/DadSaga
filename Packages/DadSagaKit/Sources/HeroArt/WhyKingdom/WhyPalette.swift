import DesignSystem
import SwiftUI

/// The colours of the child's room at night. Fixed, as the game has its own hour whatever the phone's appearance
/// (ADR-0133 §4). Nothing is read against them.
enum WhyPalette {
    static let wallTop = Color(rgb: 0x1F2A55)
    static let wall = Color(rgb: 0x3D4578)
    static let roof = Color(rgb: 0x2E3766)
    static let roofTop = Color(rgb: 0x1A2348)
    static let beam = Color(rgb: 0x55598A)
    static let floor = Color(rgb: 0x47384D)
    static let below = Color(rgb: 0x12152B)
    static let rugEdge = Color(rgb: 0x784D5C)
    static let rug = Color(rgb: 0x875966)
    static let night = Color(rgb: 0x040512)
    static let lamplight = Color(rgb: 0xFFBD66)

    static let frame = Color(rgb: 0x9E857A)
    static let pane = Color(rgb: 0x0D122B)
    static let star = Color(rgb: 0xFFF5D6)
    static let starGlow = Color(rgb: 0xFFEDB8)

    static let headboard = Color(rgb: 0x704F47)
    static let bedFoot = Color(rgb: 0x805C52)
    static let pillow = Color(rgb: 0xDBD9E6)
    static let blanket = Color(rgb: 0x57808F)
    static let blanketShade = Color(rgb: 0x4A7080)
    static let sheet = Color(rgb: 0xCCDBDB)

    static let table = Color(rgb: 0x8C5E40)
    static let tableEdge = Color(rgb: 0x6E4730)
    static let tableLeg = Color(rgb: 0x61402E)

    static let owlLight = Color(rgb: 0xFFF2C2)
    static let owl = Color(rgb: 0xFFBF61)
    static let owlShade = Color(rgb: 0xEDA352)
    static let beak = Color(rgb: 0xD97833)

    static let basket = Color(rgb: 0x9E6E45)
    static let basketRim = Color(rgb: 0xB88554)
    static let basketWeave = Color(rgb: 0x805433)
    static let basketInside = Color(rgb: 0x4D3021)

    static let bucket = Color(rgb: 0xFAC742)
    static let bucketShade = Color(rgb: 0xE5AC2B)
    static let bucketRim = Color(rgb: 0xFFDE73)
    static let boxWood = Color(rgb: 0xB35254)
    static let boxLid = Color(rgb: 0xCC6B66)
    static let boxBadge = Color(rgb: 0xF2CC8C)
    static let crank = Color(rgb: 0xDBD6CC)
    static let stick = Color(rgb: 0xA87347)
    static let stickShade = Color(rgb: 0x73472B)
    static let ink = Color(rgb: 0x211A29)
    static let note = Color(rgb: 0xFFE6A8)
}

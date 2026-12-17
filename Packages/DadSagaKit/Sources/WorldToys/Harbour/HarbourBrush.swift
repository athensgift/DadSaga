import SwiftUI

/// Draws what stands in the harbour. What sleeps has the evening's colours; its own come with its light.
@MainActor
struct HarbourBrush {
    let harbour: Harbour
    let map: HarbourMap
    let unit: Double
    private let night: Double

    init(_ harbour: Harbour) {
        self.harbour = harbour
        map = harbour.map
        unit = map.unit
        night = harbour.evening.night
    }

    // MARK: Colour

    func color(_ hex: Int, _ lit: Double = 0, _ opacity: Double = 1) -> Color {
        let warm = min(1, max(0, lit)), dark = night
        func part(_ shift: Int, _ dusk: Double, _ late: Double, _ light: Double) -> Double {
            Double((hex >> shift) & 255) / 255 * ((dusk + (late - dusk) * dark) * (1 - warm) + light * warm)
        }
        return Color(
            .sRGB, red: min(1, part(16, 0.62, 0.36, 1.03)), green: min(1, part(8, 0.52, 0.35, 0.95)),
            blue: min(1, part(0, 0.74, 0.58, 0.84)), opacity: opacity
        )
    }

    func fall(_ top: Color, _ bottom: Color, _ start: Double, _ end: Double) -> GraphicsContext.Shading {
        .linearGradient(
            Gradient(colors: [top, bottom]), startPoint: CGPoint(x: 0, y: start), endPoint: CGPoint(x: 0, y: end)
        )
    }

    func box(_ x: Double, _ y: Double, _ wide: Double, _ high: Double, _ round: Double = 0) -> Path {
        Path(roundedRect: CGRect(x: x - wide / 2, y: y - high / 2, width: wide, height: high), cornerRadius: round)
    }
    func oval(_ x: Double, _ y: Double, _ wide: Double, _ high: Double) -> Path {
        Path(ellipseIn: CGRect(x: x - wide / 2, y: y - high / 2, width: wide, height: high))
    }
    func line(_ points: CGPoint...) -> Path { Path { $0.addLines(points) } }
    func at(_ x: Double, _ y: Double) -> CGPoint { CGPoint(x: x, y: y) }

    /// Light in the air round a lamp.
    func shine(
        _ context: inout GraphicsContext, _ place: CGPoint, _ radius: Double, _ level: Double, _ hex: Int = 0xFFC261
    ) {
        guard level > 0.005 else { return }
        var glow = context
        glow.blendMode = .plusLighter
        let tone = Color(
            .sRGB, red: Double(hex >> 16 & 255) / 255, green: Double(hex >> 8 & 255) / 255, blue: Double(hex & 255) / 255
        )
        glow.fill(oval(place.x, place.y, radius * 2, radius * 2), with: .radialGradient(
            Gradient(stops: [(0, 1), (0.25, 0.55), (0.55, 0.17), (0.8, 0.04), (1, 0)].map {
                .init(color: tone.opacity($1 * level), location: $0)
            }), center: place, startRadius: 0, endRadius: radius
        ))
    }

    /// How much of his light falls on a place: less than half of it `reach` small-phone points away.
    func near(_ place: CGPoint, _ reach: Double) -> Double {
        let light = harbour.finger.light
        return exp(-hypot(place.x - light.x, place.y - light.y) / (reach * unit)) * harbour.finger.power
    }

    // MARK: In order

    /// Behind him.
    func drawFar(in context: inout GraphicsContext) {
        drawStars(in: &context)
        drawShore(in: &context)
        drawTower(in: &context)
        drawShoal(in: &context)
        if isGullFar { drawGull(in: &context) }
        for boat in harbour.boats.sorted(by: { $0.place.y < $1.place.y }) { draw(boat, in: &context) }
        drawPier(in: &context)
    }

    /// In front of him.
    func drawNear(in context: inout GraphicsContext) {
        drawTeddysBoat(in: &context, isFront: true)
        for lantern in harbour.lanterns.reversed() { draw(lantern, in: &context) }
        drawLeaps(in: &context)
        drawPost(in: &context)
        if !isGullFar { drawGull(in: &context) }
        drawDrops(in: &context)
        // His light lies a little on whatever it passes over.
        let light = harbour.finger.light
        if !map.isWater(light), light.y > map.horizon {
            shine(&context, light, 70 * unit, 0.2 * harbour.finger.power, 0xFFB765)
        }
    }

    private var isGullFar: Bool { harbour.gull.place.y < map.horizon + 0.3 * map.deep && harbour.gull.size < 0.7 }
}

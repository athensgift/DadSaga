import SwiftUI

extension HarbourBrush {
    func drawHull(_ pen: inout GraphicsContext, _ hull: HarbourHull, _ hex: Int, _ shade: Int, _ lit: Double) {
        let path = hull.outline, wide = hull.wide, high = hull.high
        pen.fill(path, with: fall(color(hex, lit), color(shade, lit * 0.8), -high - 2, 4))
        var inside = pen
        inside.clip(to: path)
        // Wet at the foot.
        inside.fill(box(0, 3, wide * 1.2, 5), with: .color(color(0x141B42, 0, 0.5)))
        inside.stroke(hull.stem, with: .color(color(shade, lit, hull.stand.across)), lineWidth: 2)
        pen.stroke(hull.rim, with: .color(color(0xF7E7C8, lit)), style: StrokeStyle(lineWidth: 2.6, lineCap: .round))
        inside.stroke(
            hull.rim.offsetBy(dx: 0, dy: 4.4), with: .color(color(shade, lit)),
            style: StrokeStyle(lineWidth: 1.1, lineCap: .round)
        )
    }

    func placed(_ context: GraphicsContext, _ boat: HarbourBoat) -> GraphicsContext {
        var pen = context
        let size = map.depth(boat.place.y) * unit
        pen.translateBy(x: boat.place.x, y: boat.place.y - boat.heave.value * map.depth(boat.place.y))
        pen.rotate(by: .radians(boat.roll.value))
        pen.scaleBy(x: size, y: size)
        return pen
    }

    /// The dark it lays on the water, and the light line where the water touches it.
    func drawShade(_ context: GraphicsContext, _ boat: HarbourBoat, wide: Double) {
        let size = map.depth(boat.place.y) * unit
        context.fill(oval(boat.place.x, boat.place.y + 4 * size, wide * 1.1 * size, 11 * size), with: .radialGradient(
            Gradient(colors: [color(0x0E1436, 0, 0.6), color(0x0E1436, 0, 0)]),
            center: at(boat.place.x, boat.place.y + 4 * size), startRadius: wide * 0.2 * size, endRadius: wide * 0.55 * size
        ))
    }

    /// Its colours in the water, in strips that the waves pull apart.
    func drawMirror(_ context: GraphicsContext, _ boat: HarbourBoat, wide: Double, _ hex: Int, _ lit: Double) {
        let size = map.depth(boat.place.y) * unit
        for index in 0..<4 {
            let down = Double(index), drift = sin(harbour.breeze * 1.5 + down * 1.4 + boat.home.x) * (1.5 + down * 1.3)
            let give = 1 + 0.12 * sin(harbour.breeze * 1.9 + down * 2.3 + boat.home.y)
            context.fill(
                box(
                    boat.place.x + drift * size, boat.place.y + (7.5 + down * 4.6) * size,
                    wide * (0.80 - down * 0.14) * give * size, 3 * size, 1.7 * size
                ),
                with: .color(color(index == 3 ? 0xFFF4E4 : hex, lit * 0.7, 0.27 - down * 0.055))
            )
        }
    }

    func drawFoam(_ context: GraphicsContext, _ boat: HarbourBoat, wide: Double) {
        let size = map.depth(boat.place.y) * unit
        let stir = min(1, abs(boat.heave.speed) / 60 + hypot(boat.speed.dx, boat.speed.dy) / 60)
        context.stroke(Path { path in
            path.move(to: at(boat.place.x - wide * 0.43 * size, boat.place.y + 2.5 * size))
            path.addQuadCurve(
                to: at(boat.place.x + wide * 0.43 * size, boat.place.y + 2.5 * size),
                control: at(boat.place.x, boat.place.y + 7 * size)
            )
        }, with: .color(color(0xF6D5CB, boat.ember.level * 0.6, 0.18 + 0.4 * stir)), style: StrokeStyle(
            lineWidth: 1.4 * size, lineCap: .round
        ))
    }

    func drawLamp(_ pen: inout GraphicsContext, _ place: CGPoint, _ level: Double, size: Double = 1) {
        let x = place.x, y = place.y, glass = box(x, y, 7.5 * size, 10 * size, 2.6 * size)
        pen.fill(box(x, y - 6 * size, 5 * size, 2.4 * size, 1), with: .color(color(0x3F2818)))
        pen.fill(glass, with: .color(color(0x6B739E)))
        pen.fill(glass, with: .color(Color(red: 1, green: 0.96, blue: 0.80).opacity(level)))
        pen.stroke(glass, with: .color(color(0x3F2818, level * 0.5)), lineWidth: 1.2 * size)
    }

    // MARK: The five

    func draw(_ boat: HarbourBoat, in context: inout GraphicsContext) {
        let level = boat.ember.level, lit = min(1, level * 0.9 + near(boat.place, 80) * 0.5)
        let stand = HarbourStand(boat.facing.value), look = HarbourBoatLook(boat.kind), wide = look.wide * stand.part
        drawShade(context, boat, wide: wide)
        drawMirror(context, boat, wide: wide, look.paint, lit)
        var pen = placed(context, boat)
        pen.scaleBy(x: boat.facing.value < 0 ? -1 : 1, y: 1)
        switch boat.kind {
        case .rowing, .skiff: drawOars(&pen, stand, level, lit)
        case .sail: drawSails(&pen, boat, stand, lit)
        case .fishing: drawCabin(&pen, stand, level, lit)
        case .awning: drawAwning(&pen, stand, level, lit)
        }
        let hull = HarbourHull(
            wide: look.wide, high: look.high, bow: look.bow, dip: look.bow * 0.9 + 2, stand: stand
        )
        drawHull(&pen, hull, look.paint, look.shade, lit)
        drawFoam(context, boat, wide: wide)
        shine(&context, map.lampPlace(boat), 17 * map.depth(boat.place.y) * unit, level * 0.9)
    }

    private func drawOars(_ pen: inout GraphicsContext, _ stand: HarbourStand, _ level: Double, _ lit: Double) {
        // Where things along it are, and how wide, as it turns.
        let side = stand.side, part = stand.part
        pen.stroke(line(at(-25 * side, -10), at(-25 * side, -38)), with: .color(wood(lit)), lineWidth: 2)
        drawLamp(&pen, at(-25 * side, -33), level)
        // An oar at rest.
        pen.stroke(
            line(at(-6 * side, -17), at(27 * side, -24)), with: .color(color(0xD9A878, lit)),
            style: StrokeStyle(lineWidth: 2, lineCap: .round)
        )
        pen.fill(box(8 * side, -15, 15 * part, 8, 3), with: .color(color(0xF0D589, lit)))
        pen.fill(box(8 * side, -17, 16 * part, 3, 1.5), with: .color(color(0xD9525A, lit)))
    }

    private func drawSails(_ pen: inout GraphicsContext, _ boat: HarbourBoat, _ stand: HarbourStand, _ lit: Double) {
        pen.stroke(line(at(0, -8), at(0, -72)), with: .color(wood(lit)), lineWidth: 2.4)
        // The sail fills as it wakes. Edge on it is as thin as a sail is.
        let level = boat.ember.level, full = 3 + 8 * level, mast = pen
        pen.scaleBy(x: max(0.04, stand.side), y: 1)
        let sail = Path { path in
            path.move(to: at(-2, -60))
            path.addQuadCurve(to: at(-27, -18), control: at(-12 - full * 1.2, -42))
            path.addQuadCurve(to: at(-2, -18), control: at(-14, -15))
            path.closeSubpath()
        }
        pen.fill(sail, with: fall(color(0xFFF3DE, lit), color(0xE0BFB2, lit), -60, -16))
        pen.stroke(line(at(-11 - full * 0.4, -41), at(-2, -40)), with: .color(color(0xC9A79E, lit, 0.7)), lineWidth: 1)
        pen.fill(Path { path in
            path.move(to: at(2, -58))
            path.addQuadCurve(to: at(26, -17), control: at(10 + full, -38))
            path.addQuadCurve(to: at(2, -22), control: at(14, -17))
            path.closeSubpath()
        }, with: fall(color(0xE5686A, lit), color(0xB33F52, lit), -58, -16))
        pen.fill(Path { path in
            let flap = sin(harbour.breeze * 3.2 + boat.home.x) * 2
            path.move(to: at(0, -80))
            path.addQuadCurve(to: at(-12, -77 + flap), control: at(-6, -81 - flap))
            path.addQuadCurve(to: at(0, -74), control: at(-6, -74 + flap))
        }, with: .color(color(0xF6C544, lit)))
        pen = mast
        drawLamp(&pen, at(0, -66), level, size: 0.8)
        pen.stroke(line(at(0, -72), at(0, -81)), with: .color(wood(lit)), lineWidth: 1.4)
    }

    private func drawCabin(_ pen: inout GraphicsContext, _ stand: HarbourStand, _ level: Double, _ lit: Double) {
        let side = stand.side, part = max(stand.part, 0.7)
        pen.stroke(line(at(8 * side, -20), at(8 * side, -62)), with: .color(wood(lit)), lineWidth: 2.4)
        pen.stroke(
            line(at(-34 * side, -15), at(8 * side, -60), at(38 * side, -20)), with: .color(color(0xE9D6C6, lit, 0.5)),
            lineWidth: 0.8
        )
        for (x, y, hex) in [
            (-23.5, -26.0, 0xFFD36B), (-13, -37.5, 0xFF9C6B), (-2.5, -49, 0xFFE9A6), (17.5, -47.5, 0xFF9C6B),
            (27.5, -34, 0xFFD36B)
        ] {
            pen.fill(oval(x * side, y + 1.6, 3.4, 3.4), with: .color(color(0x7A7398)))
            pen.fill(oval(x * side, y + 1.6, 3.4, 3.4), with: .color(color(hex, 1, level)))
        }
        pen.fill(box(-12 * side, -23, 25 * part, 19, 3), with: fall(color(0xFFF4E4, lit), color(0xDDC7C2, lit), -33, -14))
        pen.fill(box(-12 * side, -33, 30 * part, 4, 2), with: .color(color(0xC64A55, lit)))
        for x in [-18.0, -6] {
            let pane = box(-12 * side + (x + 12) * part, -24.5, 7.5 * part, 7.5, 1.6)
            pen.fill(pane, with: .color(color(0x4C5480)))
            pen.fill(pane, with: .color(Color(red: 1, green: 0.86, blue: 0.55).opacity(level)))
        }
        drawLamp(&pen, at(8 * side, -54), level, size: 0.85)
    }

    private func drawAwning(_ pen: inout GraphicsContext, _ stand: HarbourStand, _ level: Double, _ lit: Double) {
        let part = stand.part
        for x in [-23.0, 23] {
            pen.stroke(line(at(x * part, -10), at(x * part, -42)), with: .color(wood(lit)), lineWidth: 2)
        }
        pen.stroke(line(at(0, -38), at(0, -32)), with: .color(wood(lit)), lineWidth: 1)
        for index in 0..<6 {
            let x = -27.5 + Double(index) * 11
            let stripe = Path(
                roundedRect: CGRect(x: (x - 5.5) * part, y: -48, width: 11 * part, height: 13),
                cornerRadii: .init(bottomLeading: 5 * part, bottomTrailing: 5 * part)
            )
            pen.fill(stripe, with: .color(color(index.isMultiple(of: 2) ? 0xD9525A : 0xFFF4E4, lit)))
        }
        drawLamp(&pen, at(0, -27), level)
    }

    private func wood(_ lit: Double) -> Color { color(0x6B4633, lit) }

    // MARK: The teddy's

    private static let teddyWide = 104.0

    func drawTeddysBoat(in context: inout GraphicsContext, isFront: Bool) {
        guard harbour.voyage.teddy != .away else { return }
        let boat = harbour.voyage.boat, lit = 0.86
        let stand = HarbourStand(boat.facing.value), side = stand.side, part = stand.part
        if !isFront {
            drawShade(context, boat, wide: Self.teddyWide * part)
            drawMirror(context, boat, wide: Self.teddyWide * part, 0xE8785E, lit)
        }
        var pen = placed(context, boat)
        pen.scaleBy(x: boat.facing.value < 0 ? -1 : 1, y: 1)
        let hull = HarbourHull(wide: 100, high: 24, bow: 3, dip: 15, foot: 5, stand: stand)
        if !isFront {
            let inside = oval(side, -23, 100 * part, 15)
            pen.fill(inside, with: .color(color(0x5A3A34, 0.5)))
            pen.fill(box(0, -21, 50 * part, 9, 4), with: .color(color(0xF6C544, lit)))
            // Its lamp is at the stern, out of their way.
            pen.stroke(Path { path in
                path.move(to: at(-44 * side, -22))
                path.addCurve(to: at(-39 * side, -62), control1: at(-56 * side, -46), control2: at(-50 * side, -66))
            }, with: .color(color(0x6B4633, lit)), style: StrokeStyle(lineWidth: 2.6, lineCap: .round))
            drawLamp(&pen, at(-39 * side, -56), 1, size: 1.15)
            pen.stroke(inside, with: .color(color(0xF7E7C8, lit)), lineWidth: 2.4)
            return
        }
        let path = hull.outline
        pen.fill(path, with: fall(color(0xE8785E, lit), color(0xA63F50, lit), -26, 6))
        var boards = pen
        boards.clip(to: path)
        boards.stroke(hull.rim.offsetBy(dx: 0, dy: 11), with: .color(color(0xFFF1DC, lit)), lineWidth: 3)
        boards.stroke(hull.stem, with: .color(color(0xA63F50, lit, stand.across)), lineWidth: 2.4)
        boards.fill(box(0, 5, 120, 6), with: .color(color(0x141B42, 0, 0.45)))
        pen.stroke(hull.rim, with: .color(color(0xF7E7C8, lit)), style: StrokeStyle(lineWidth: 4, lineCap: .round))
        drawFoam(context, boat, wide: Self.teddyWide * part)
        shine(&context, map.lampPlace(boat, isTeddys: true), 34 * map.depth(boat.place.y) * unit, 0.7)
    }
}

/// How big each boat's hull is, and its paint, above and at the water.
private struct HarbourBoatLook {
    let wide: Double, high: Double, bow: Double
    let paint: Int, shade: Int

    init(_ kind: HarbourBoat.Kind) {
        (wide, high, bow, paint, shade) = switch kind {
        case .rowing: (62, 13, 5, 0xF2B84B, 0xB9772F)
        case .skiff: (62, 13, 5, 0x5FB08A, 0x2F7266)
        case .sail: (60, 12, 5, 0x35A0A8, 0x1C5F70)
        case .fishing: (72, 15, 7, 0x4D6FB5, 0x2C3F7C)
        case .awning: (64, 12, 4, 0x8C5BA6, 0x553672)
        }
    }
}

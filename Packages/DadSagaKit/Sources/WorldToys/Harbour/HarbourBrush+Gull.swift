import SwiftUI

extension HarbourBrush {
    /// The gull as it stands at one moment, drawn facing left.
    private struct GullLook {
        /// How far its wings are open, 0 to 1, how much it is awake, and how much it flies.
        let open: Double, awake: Double, flying: Double
        let beat: Double, stretch: Double
        let lit: Double
        let feather: Color, shade: Color, grey: Color, tip: Color, orange: Color
    }

    func drawGull(in context: inout GraphicsContext) {
        let gull = harbour.gull, look = look(of: gull)
        var pen = context
        pen.translateBy(x: gull.place.x, y: gull.place.y)
        pen.scaleBy(x: unit * gull.size, y: unit * gull.size)
        let way = -gull.facing.value
        pen.scaleBy(x: way < 0 ? min(-0.2, way) : max(0.2, way), y: 1)
        pen.translateBy(x: 0, y: -24)
        pen.rotate(by: .radians(-gull.tilt.value))
        pen.translateBy(x: 0, y: 24)
        let sunk = 8 * (1 - look.awake) + sin(harbour.breeze * 1.5) * 0.5 * (1 - look.awake)
        if look.open > 0.04 { drawFarWing(&pen, look) }
        if look.flying < 0.9 { drawLegs(&pen, look, sunk: sunk) }
        pen.translateBy(x: 0, y: sunk)
        drawBody(&pen, look)
        drawHead(&pen, look)
        drawNearWing(&pen, look)
    }

    private func look(of gull: Gull) -> GullLook {
        let open = min(1.05, max(0, gull.spread.value))
        let near = near(CGPoint(x: gull.place.x, y: gull.place.y - 20 * unit), 90)
        let lit = 0.18 + 0.75 * near + 0.1 * harbour.evening.lamp
        return GullLook(
            open: open, awake: min(1, max(0, gull.awake.value)), flying: gull.isFlying ? open : 0, beat: gull.beat,
            stretch: gull.stretch.value, lit: lit, feather: color(0xFBF8FC, lit), shade: color(0xCFC8E0, lit),
            grey: color(0x9AA2C4, lit), tip: color(0x45456A, lit), orange: color(0xF7A83B, lit)
        )
    }

    private func drawLegs(_ pen: inout GraphicsContext, _ look: GullLook, sunk: Double) {
        for x in [-3.0, 5] {
            pen.stroke(
                line(at(x, -14 + sunk * 0.6), at(x, -1)), with: .color(look.orange),
                style: StrokeStyle(lineWidth: 2.3 * (1 - look.flying), lineCap: .round)
            )
            pen.stroke(
                line(at(x + 1, -0.6), at(x - 6, -0.6)), with: .color(look.orange),
                style: StrokeStyle(lineWidth: 2.6 * (1 - look.flying), lineCap: .round)
            )
        }
    }

    private func drawBody(_ pen: inout GraphicsContext, _ look: GullLook) {
        for (turn, tone) in [(4.0, look.tip), (-3, look.shade)] {
            pen.fill(Path { path in
                path.move(to: at(15, -29))
                path.addQuadCurve(to: at(37, -27 + turn), control: at(26, -31 + turn * 0.5))
                path.addQuadCurve(to: at(14, -21), control: at(26, -22 + turn * 0.5))
            }, with: .color(tone))
        }
        let flying = look.flying, long = 2 * flying
        pen.fill(Path { path in
            path.move(to: at(-22 - long, -27))
            path.addCurve(to: at(24, -27), control1: at(-19, -40 + 3 * flying), control2: at(6, -39 + 3 * flying))
            path.addCurve(
                to: at(-22 - long, -27), control1: at(15, -9 - 2 * flying), control2: at(-20, -8 - 2 * flying)
            )
        }, with: fall(look.feather, look.shade, -38, -10))
    }

    /// In between its shoulders as it sleeps, up as it stretches, forward as it flies.
    private func drawHead(_ pen: inout GraphicsContext, _ look: GullLook) {
        let flying = look.flying, asleep = 1 - look.awake, reach = look.stretch * 9 * (1 - flying)
        let head = at(-14 - 9 * flying + 5 * asleep, -45 - reach + 12 * flying + 8 * asleep)
        pen.stroke(
            line(at(-11 - 3 * flying, -29), at(head.x + 2, head.y + 2)), with: .color(look.feather),
            style: StrokeStyle(lineWidth: 16, lineCap: .round)
        )
        var face = pen
        face.translateBy(x: head.x, y: head.y)
        face.rotate(by: .degrees(-18 * asleep))
        face.fill(Path { path in
            path.move(to: at(-8, -3.5))
            path.addQuadCurve(to: at(-25, 4), control: at(-22, -4))
            path.addQuadCurve(to: at(-8, 4.5), control: at(-18, 4.5))
        }, with: .color(look.orange))
        face.fill(oval(-20, 2.4, 2.8, 2.8), with: .color(color(0xD9525A, look.lit)))
        face.fill(oval(0, 0, 23, 22), with: .color(look.feather))
        drawEye(&face, look)
    }

    /// The lid goes up over a round eye.
    private func drawEye(_ face: inout GraphicsContext, _ look: GullLook) {
        let eye = max(0, (look.awake - 0.25) / 0.75)
        guard eye > 0.08 else {
            face.stroke(Path { path in
                path.move(to: at(-8, -2))
                path.addQuadCurve(to: at(-0.5, -2), control: at(-4, 2.4))
            }, with: .color(color(0x2B2740, look.lit * 0.4)), style: StrokeStyle(lineWidth: 1.7, lineCap: .round))
            return
        }
        face.fill(oval(-4, -1.5, 8.6, 8.6 * eye), with: .color(.white))
        face.stroke(oval(-4, -1.5, 8.6, 8.6 * eye), with: .color(look.orange), lineWidth: 1.1)
        face.fill(oval(-5.2, -1.3, 4.4, min(4.4, 8 * eye)), with: .color(color(0x1D1B26)))
        face.fill(oval(-5.9, -2.3, 1.4 * eye, 1.4 * eye), with: .color(.white))
    }

    // MARK: Its wings

    private func drawFarWing(_ pen: inout GraphicsContext, _ look: GullLook) {
        pen.fill(wing(look.open, look.beat - 0.04, isFar: true), with: .linearGradient(
            Gradient(colors: [color(0x7F87AE, look.lit), color(0x3B3C5C, look.lit)]),
            startPoint: at(0, -28), endPoint: wingTip(look.open, look.beat - 0.04, isFar: true)
        ))
    }

    private func drawNearWing(_ pen: inout GraphicsContext, _ look: GullLook) {
        pen.fill(wing(look.open, look.beat, isFar: false), with: .linearGradient(
            Gradient(stops: [
                .init(color: look.grey, location: 0), .init(color: look.grey, location: 0.55),
                .init(color: look.tip, location: 0.86)
            ]),
            startPoint: at(-2, -28), endPoint: wingTip(look.open, look.beat, isFar: false)
        ))
    }

    private func wingTip(_ open: Double, _ beat: Double, isFar: Bool) -> CGPoint {
        let late = sin((beat - 0.1) * 2 * .pi), far = isFar ? -7.0 : 0
        return at(32 + (14 + far - 32) * open, -23 + (-34 - 34 * late + 23) * open)
    }

    /// One shape from folded along its back to wide open: each of its points goes from one place to the other.
    private func wing(_ open: Double, _ beat: Double, isFar: Bool) -> Path {
        let rise = sin(beat * 2 * .pi), far = isFar ? -6.0 : 0, tip = wingTip(open, beat, isFar: isFar)
        func mix(_ folded: CGPoint, _ spread: CGPoint) -> CGPoint {
            at(folded.x + (spread.x - folded.x) * open, folded.y + (spread.y - folded.y) * open)
        }
        let front = mix(at(-9, -29), at(-10 + far, -30)), back = mix(at(6, -18), at(13 + far, -27))
        return Path { path in
            path.move(to: front)
            path.addCurve(
                to: tip, control1: mix(at(-3, -38), at(-13 + far, -36 - 24 * rise)),
                control2: mix(at(17, -34), at(-5 + far, -40 - 32 * rise))
            )
            path.addCurve(
                to: back, control1: mix(at(22, -20), at(15 + far, -32 - 24 * rise)),
                control2: mix(at(14, -15), at(15 + far, -28 - 12 * rise))
            )
            path.addQuadCurve(to: front, control: mix(at(-8, -17), at(far, -22)))
        }
    }
}

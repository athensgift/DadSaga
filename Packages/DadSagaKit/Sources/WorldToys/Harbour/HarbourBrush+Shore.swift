import SwiftUI

// The sky and the far shore.

extension HarbourBrush {
    func drawStars(in context: inout GraphicsContext) {
        for star in harbour.stars {
            let level = max(star.ember.level, star.rank > 0.86 ? 0.35 : 0)
            guard level > 0.01 else { continue }
            let twinkle = 0.8 + 0.2 * sin(harbour.breeze * (0.8 + star.phase) + star.phase * 20)
            let size = star.size * (0.5 + 0.8 * level)
            // They fade into the light by the horizon.
            let clear = min(1, 1.35 * (1 - star.place.y / map.horizon))
            context.fill(
                oval(star.place.x, star.place.y, size, size), with: .color(.white.opacity(level * twinkle * clear))
            )
            if star.size > 2 * unit {
                context.fill(oval(star.place.x, star.place.y, size * 4.5, size * 4.5), with: .radialGradient(
                    Gradient(colors: [Color(red: 1, green: 0.95, blue: 0.82).opacity(0.4 * level * twinkle * clear), .clear]),
                    center: star.place, startRadius: 0, endRadius: size * 2.25
                ))
            }
        }
    }

    func drawShore(in context: inout GraphicsContext) {
        let foot = map.horizon + 1.5
        for (index, house) in harbour.houses.enumerated() {
            let wall = color([0x6C5B86, 0x7A5F80, 0x5F5584][index % 3]), roof = color([0x7E4660, 0x5A4470, 0x8A4F5C][index % 3])
            let x = house.x, top = foot - house.height, wide = house.width
            let rise = (house.isSteep ? 8.5 : 5) * unit
            if house.hasChimney { context.fill(box(x + wide * 0.72, top - rise * 0.62, 3 * unit, 7 * unit), with: .color(roof)) }
            context.fill(Path(CGRect(x: x, y: top, width: wide, height: house.height)), with: .color(wall))
            context.fill(Path { path in
                path.addLines([at(x - 1.5 * unit, top), at(x + wide * 0.5, top - rise), at(x + wide + 1.5 * unit, top)])
                path.closeSubpath()
            }, with: .color(roof))
        }
        for window in harbour.windows {
            let pane = box(window.place.x, window.place.y, window.size, window.size * 1.25, 0.6 * unit)
            context.fill(pane, with: .color(color(0x3A3560)))
            context.fill(pane, with: .color(Color(red: 1, green: 0.85, blue: 0.52).opacity(window.ember.level)))
        }
        // A quay under them, out of the water.
        let across = map.size.width, villages = map.villages
        for (start, end) in [
            (-0.02 * across, villages[0].upperBound + 12 * unit), (villages[1].lowerBound - 7 * unit, 1.02 * across)
        ] {
            context.fill(
                Path(
                    roundedRect: CGRect(x: start, y: foot - 1.2 * unit, width: end - start, height: 3.4 * unit),
                    cornerRadius: 1.6 * unit
                ), with: .color(color(0x53477A))
            )
        }
    }

    /// The lighthouse on its rock, its place the middle of its lamp.
    func drawTower(in context: inout GraphicsContext) {
        var pen = context
        pen.translateBy(x: map.lamp.x, y: map.lamp.y)
        pen.scaleBy(x: unit, y: unit)
        let lit = harbour.evening.lamp * 0.35
        drawRock(&pen, lit)
        drawWalls(&pen, lit)
        drawLampRoom(&pen, lit)
    }

    private func drawRock(_ pen: inout GraphicsContext, _ lit: Double) {
        // The tower upside down in the water, in strips.
        for index in 0..<9 {
            let down = Double(index), drift = sin(harbour.breeze * 1.3 + down * 1.1) * (0.6 + down * 0.45)
            pen.fill(box(drift, 92 + down * 5.2, 23 - down * 1.1, 3.2, 1.6), with: .color(
                color([3, 4, 7, 8].contains(index) ? 0xDD5560 : 0xFFF6F4, lit, 0.24 - down * 0.02)
            ))
        }
        // Its rock.
        pen.fill(Path { path in
            path.move(to: at(-50, 87))
            path.addCurve(to: at(-12, 70), control1: at(-44, 76), control2: at(-26, 72))
            path.addCurve(to: at(22, 71), control1: at(0, 67), control2: at(12, 67))
            path.addCurve(to: at(47, 87), control1: at(34, 74), control2: at(42, 80))
            path.closeSubpath()
        }, with: fall(color(0x6B5E8E), color(0x40365F), 68, 87))
        pen.fill(Path { path in
            path.move(to: at(-34, 80))
            path.addQuadCurve(to: at(0, 73), control: at(-20, 70))
            path.addQuadCurve(to: at(-34, 80), control: at(-12, 80))
        }, with: .color(color(0x8577A6, 0, 0.7)))
    }

    private func drawWalls(_ pen: inout GraphicsContext, _ lit: Double) {
        // The keeper's house.
        pen.fill(box(21, 66, 17, 11), with: .color(color(0xD9CBD8, lit)))
        pen.fill(Path { $0.addLines([at(11, 61), at(21, 54), at(32, 61)]) }, with: .color(color(0xA84653, lit)))
        let tower = Path { path in
            path.addLines([at(-8.5, 9), at(8.5, 9), at(13, 73), at(-13, 73)])
            path.closeSubpath()
        }
        pen.fill(tower, with: .linearGradient(
            Gradient(colors: [color(0xC9B8CF, lit), color(0xFFF6F4, lit), color(0xB7A4C4, lit)]),
            startPoint: at(-12, 0), endPoint: at(12, 0)
        ))
        var bands = pen
        bands.clip(to: tower)
        for y in [23.0, 47] {
            bands.fill(box(0, y, 40, 11), with: .linearGradient(
                Gradient(colors: [color(0xA63B4F, lit), color(0xDD5560, lit), color(0x8F3350, lit)]),
                startPoint: at(-12, 0), endPoint: at(12, 0)
            ))
        }
        pen.fill(box(0, 35, 4, 6, 2), with: .color(color(0x453A63)))
        pen.fill(Path { path in
            path.move(to: at(-3.5, 73))
            path.addLine(to: at(-3.5, 66))
            path.addQuadCurve(to: at(3.5, 66), control: at(0, 61))
            path.addLine(to: at(3.5, 73))
        }, with: .color(color(0x453A63)))
    }

    private func drawLampRoom(_ pen: inout GraphicsContext, _ lit: Double) {
        let glass = box(0, 0, 13, 14, 1.5)
        pen.fill(glass, with: .color(color(0x7F88B5)))
        pen.fill(glass, with: .color(Color(red: 1, green: 0.95, blue: 0.76).opacity(0.25 + 0.75 * harbour.evening.lamp)))
        for x in [-6.5, 0, 6.5] { pen.fill(box(x, 0, 1.2, 14), with: .color(color(0x453A63))) }
        pen.fill(box(0, 8, 24, 3, 1.5), with: .color(color(0x453A63)))
        pen.fill(Path { path in
            path.move(to: at(-9.5, -7))
            path.addQuadCurve(to: at(0, -17), control: at(-7, -15))
            path.addQuadCurve(to: at(9.5, -7), control: at(7, -15))
            path.closeSubpath()
        }, with: .color(color(0xC64A55, lit)))
        pen.fill(oval(0, -18, 3.4, 3.4), with: .color(color(0xC64A55, lit)))
    }
}

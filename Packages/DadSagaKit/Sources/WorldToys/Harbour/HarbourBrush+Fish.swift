import SwiftUI

extension HarbourBrush {
    func drawShoal(in context: inout GraphicsContext) {
        for (index, fish) in harbour.shoal.enumerated() where fish.leap == nil {
            let size = map.depth(fish.place.y) * unit
            let light = harbour.finger.light
            let near = exp(-hypot(fish.place.x - light.x, (fish.place.y - light.y) * 1.5) / (74 * unit)) * harbour.finger.power
            guard near > 0.02 else { continue }
            var pen = context
            pen.translateBy(x: fish.place.x, y: fish.place.y)
            pen.scaleBy(x: 1, y: 0.62)
            pen.rotate(by: .radians(atan2(fish.speed.dy / 0.62, fish.speed.dx)))
            pen.scaleBy(x: size, y: size)
            let wag = sin(harbour.time * 9 + Double(index) * 2) * 4
            pen.fill(
                fishOutline(wag), with: .color(Color(red: 0.98, green: 0.56, blue: 0.28).opacity(min(0.62, near * 1.1)))
            )
            pen.fill(
                oval(5, -1.5, 13, 2.6), with: .color(Color(red: 1, green: 0.8, blue: 0.5).opacity(min(0.5, near * 0.8)))
            )
        }
    }

    /// Nose to the right, its middle at the origin.
    private func fishOutline(_ wag: Double) -> Path {
        Path { path in
            path.move(to: at(15, 0))
            path.addCurve(to: at(-11, -1 + wag * 0.3), control1: at(8, -8), control2: at(-3, -6))
            path.addQuadCurve(to: at(-20, -6 + wag), control: at(-15, -3 + wag * 0.6))
            path.addQuadCurve(to: at(-20, 6 + wag), control: at(-16, wag))
            path.addQuadCurve(to: at(-11, 1 + wag * 0.3), control: at(-15, 3 + wag * 0.6))
            path.addCurve(to: at(15, 0), control1: at(-3, 6), control2: at(8, 8))
        }
    }

    func drawLeaps(in context: inout GraphicsContext) {
        for fish in harbour.shoal {
            guard let leap = fish.leap, leap.time > 0 else { continue }
            let part = min(1, leap.time / leap.seconds), size = map.depth(leap.start.y) * unit
            let x = leap.start.x + (leap.end.x - leap.start.x) * part
            let y = leap.start.y + (leap.end.y - leap.start.y) * part
            let above = 4 * part * (1 - part) * leap.height
            let rise = -4 * (1 - 2 * part) * leap.height
            var pen = context
            // Out of the water and into it again: nothing of it shows under the surface.
            pen.clip(to: Path(CGRect(x: x - 60 * unit, y: y - 300 * unit, width: 120 * unit, height: 300 * unit)))
            pen.translateBy(x: x, y: y - above + 6 * size)
            pen.rotate(by: .radians(atan2(rise, leap.end.x - leap.start.x)))
            if leap.end.x < leap.start.x { pen.scaleBy(x: 1, y: -1) }
            pen.scaleBy(x: size * 1.12, y: size * 1.12)
            drawFish(&pen, wag: sin(leap.time * 22) * 4)
        }
    }

    /// Out of the water, in its own colours.
    private func drawFish(_ pen: inout GraphicsContext, wag: Double) {
        let fin = Color(red: 0.89, green: 0.48, blue: 0.30)
        pen.fill(Path { path in
            path.move(to: at(3, -5))
            path.addQuadCurve(to: at(-7, -8), control: at(-2, -11))
            path.addLine(to: at(-5, -3))
        }, with: .color(fin))
        let scales = [
            Color(red: 0.98, green: 0.62, blue: 0.34), Color(red: 1, green: 0.86, blue: 0.60),
            Color(red: 1, green: 0.96, blue: 0.86)
        ]
        pen.fill(fishOutline(wag), with: .linearGradient(
            Gradient(colors: scales), startPoint: at(0, -6), endPoint: at(0, 6)
        ))
        pen.fill(Path { path in
            path.move(to: at(4, 1))
            path.addQuadCurve(to: at(-5, 6), control: at(-2, 2))
            path.addQuadCurve(to: at(4, 1), control: at(2, 5))
        }, with: .color(fin))
        pen.fill(oval(9.5, -1.6, 2.8, 2.8), with: .color(Color(red: 0.13, green: 0.11, blue: 0.2)))
        pen.fill(oval(9.9, -2.1, 1, 1), with: .color(.white))
    }

    func drawDrops(in context: inout GraphicsContext) {
        for drop in harbour.drops {
            let fast = min(2.4, 1 + hypot(drop.speed.dx, drop.speed.dy) / 260)
            var pen = context
            pen.translateBy(x: drop.place.x, y: drop.place.y)
            pen.rotate(by: .radians(atan2(drop.speed.dy, drop.speed.dx)))
            pen.fill(
                oval(0, 0, drop.size * fast, drop.size),
                with: .color(color(0xFFE6DC, 0.35 + near(drop.place, 90), min(0.9, drop.age * 16)))
            )
        }
    }
}

import SwiftUI

/// A colour at one height of the picture: at dusk, and in the night it goes into.
private struct Tone {
    let place: Double, dusk: Int, dark: Int

    init(_ place: Double, _ dusk: Int, _ dark: Int) {
        self.place = place
        self.dusk = dusk
        self.dark = dark
    }
}

/// The sky and the water without the sea's shader: plain, with the same light, until it is compiled and for good if it
/// can't be (ADR-0146 §5).
extension HarbourBrush {
    func drawBackdrop(in context: inout GraphicsContext) {
        let size = map.size, horizon = map.horizon, deep = size.height - horizon
        let sky = [
            Tone(0, 0x1B2150, 0x090E2C), Tone(0.28, 0x3F3578, 0x121A45), Tone(0.58, 0x7E4786, 0x272C63),
            Tone(0.83, 0xC9667C, 0x4A3D74), Tone(1, 0xF2A06A, 0x8A5A72)
        ]
        let water = [
            Tone(0, 0xC27E80, 0x64486E), Tone(0.2, 0x8A5482, 0x333260), Tone(0.55, 0x533F79, 0x1A2353),
            Tone(1, 0x3F3A70, 0x101848)
        ]
        context.fill(Path(CGRect(x: 0, y: 0, width: size.width, height: horizon)), with: late(sky, 0, horizon))
        drawHills(in: &context)
        context.fill(
            Path(CGRect(x: 0, y: horizon, width: size.width, height: deep)), with: late(water, horizon, size.height)
        )
        drawLights(in: &context)
    }

    private func late(_ stops: [Tone], _ start: Double, _ end: Double) -> GraphicsContext.Shading {
        .linearGradient(
            Gradient(stops: stops.map { .init(color: late($0.dusk, $0.dark), location: $0.place) }),
            startPoint: at(0, start), endPoint: at(0, end)
        )
    }

    /// A colour on its way from the dusk's to the night's.
    private func late(_ dusk: Int, _ dark: Int) -> Color {
        let night = harbour.evening.night
        func part(_ shift: Int) -> Double {
            (Double((dusk >> shift) & 255) * (1 - night) + Double((dark >> shift) & 255) * night) / 255
        }
        return Color(.sRGB, red: part(16), green: part(8), blue: part(0))
    }

    private func drawHills(in context: inout GraphicsContext) {
        let wide = map.size.width, horizon = map.horizon
        func hill(_ high: (Double) -> Double) -> Path {
            Path { path in
                path.move(to: at(0, horizon))
                for x in stride(from: 0, through: wide + 6, by: 6) { path.addLine(to: at(x, horizon - high(x / unit) * unit)) }
                path.addLine(to: at(wide + 6, horizon))
            }
        }
        // Open sea in the middle.
        func shore(_ x: Double, _ near: Double, _ far: Double) -> Double {
            let across = x * unit / wide
            return max(0, across < 0.5 ? 1 - across / near : 1 - (1 - across) / (1 - far))
        }
        context.fill(hill { (33 + 11 * sin($0 * 0.014 + 0.6) + 5 * sin($0 * 0.037)) * min(1, 1.8 * shore($0, 0.5, 0.66)) },
                     with: .color(late(0x6A4A7C, 0x2A2A58)))
        context.fill(hill { (19 + 7 * sin($0 * 0.021 + 2.2)) * min(1, 1.8 * shore($0, 0.4, 0.84)) },
                     with: .color(late(0x43386A, 0x1C1F47)))
    }

    /// His own, the small one that shows him the water, and every lamp's on the water under it.
    private func drawLights(in context: inout GraphicsContext) {
        for light in harbour.lights {
            let foot = Double(light.place.z), level = Double(light.color.w), reach = Double(light.place.w)
            var glint = context
            glint.translateBy(x: Double(light.place.x), y: foot + reach * 0.55)
            glint.scaleBy(x: 0.16, y: 1)
            shine(&glint, .zero, reach * 0.6, level * 0.4)
        }
        let finger = harbour.finger, hint = harbour.hint
        for (place, power) in [(finger.light, finger.power), (hint.place, hint.power * 0.62)] {
            var pool = context
            pool.translateBy(x: place.x, y: place.y)
            pool.scaleBy(x: 1, y: map.isWater(place) ? 0.62 : 1)
            shine(&pool, .zero, 130 * map.depth(place.y) * unit, power * 0.9, 0xFFA23C)
        }
    }
}

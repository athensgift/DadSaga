import SwiftUI

extension Ink {
    /// How high over its foot the balloon's basket floats.
    static func hover(_ figure: Figure) -> Double {
        let leap = 22 * figure.leap * (1 - 0.5 * figure.load)
        return ease(figure.life, 0.1, 1) * (16 + 5 * sin(figure.time * 1.2) + leap + 22 * figure.load)
    }

    /// The ball flies.
    mutating func balloon(_ figure: Figure) {
        let fill = ease(figure.life, 0, 0.75), open = ease(figure.life, 0.3, 0.9), time = figure.time
        let drift = fill * 2.6 * sin(time * 0.9)
        at(Dot(x: fill * 6 * sin(time * 0.6), y: -Self.hover(figure)), turn: drift) { ink in
            let middle = mix(-22, -118, fill), size = mix(22, 42, fill) * (1 + 0.1 * figure.leap)
            let cloth = (0..<36).map { index in
                let angle = Double(index) / 36 * 2 * .pi, down = sin(angle), low = max(0, down) * fill
                return Dot(x: cos(angle) * size * (1 - 0.5 * low * low * low), y: middle + down * size * (1 + 0.28 * low))
            }
            ink.add(Form.polygon(cloth))
            let mouth = middle + size * mix(0.4, 1.2, open), floor = mix(middle + 12, -8, open)
            let wide = mix(6, 15, open) * (1 + 0.5 * figure.load)
            for side in [-1.0, 0, 1] {
                ink.add(Form.limb(Dot(x: side * 11 * open, y: mouth), Dot(x: side * wide, y: floor - 13), 2), fine: true)
            }
            ink.add(Form.polygon([
                Dot(x: -wide, y: floor - 16), Dot(x: wide, y: floor - 16), Dot(x: wide * 0.8, y: floor + 3),
                Dot(x: -wide * 0.8, y: floor + 3)
            ]))
            ink.add(Form.limb(Dot(x: -wide, y: floor - 16), Dot(x: wide, y: floor - 16), 4 * open), fine: true)
            // Its seams let the light through.
            for side in [-1.0, 1] {
                let seam = [0.0, 0.25, 0.5, 0.75, 1].map { part in
                    Dot(x: side * sin(part * .pi * 0.86 + 0.2) * size * 0.42, y: middle - size * 0.93 + part * size * 1.98)
                }
                ink.hole(Form.line(seam, 2 * open), open * 0.75)
            }
        }
    }
}

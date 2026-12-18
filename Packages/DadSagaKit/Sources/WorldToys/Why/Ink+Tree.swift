import SwiftUI

extension Ink {
    /// The stick grows.
    mutating func tree(_ figure: Figure) {
        let rise = ease(figure.life, 0, 0.45), grow = ease(figure.life, 0.15, 0.7), time = figure.time
        let sway = rise * (1.6 * sin(time * 1.1) + figure.leap * 5 * sin(figure.trick * 8 * .pi))
        let angle = -90 * rise * .pi / 180, length = mix(54, 84, grow)
        let base = mix(Dot(x: -27, y: -6), Dot(x: 0, y: -2), rise)
        let top = Dot(x: base.x + cos(angle) * length, y: base.y + sin(angle) * length)
        at(.zero, turn: sway) { ink in
            ink.add(Form.limb(base, mix(base, top, 0.55), mix(12, 14, grow)))
            ink.add(Form.limb(base, top, mix(12, 9, grow)))
            // Its roots.
            ink.add(Form.round([
                Dot(x: base.x - 5, y: -16 * grow), Dot(x: base.x - 19 * grow, y: 2), Dot(x: base.x, y: 1),
                Dot(x: base.x + 19 * grow, y: 2), Dot(x: base.x + 5, y: -16 * grow)
            ]))
            func branch(_ height: Double, _ end: CGPoint, _ width: Double, _ start: Double) {
                let out = ease(figure.life, start, start + 0.35), from = mix(base, top, height)
                let middle = Dot(x: (from.x + end.x) / 2, y: (from.y + end.y) / 2 + 5)
                ink.add(Form.line([from, mix(from, middle, out), mix(from, end, out)], width * (0.35 + 0.65 * out)))
            }
            // Low on the right is a branch to sit on.
            branch(0.42, Dot(x: 46, y: -54), 6.5, 0.3)
            branch(0.5, Dot(x: -34, y: -72), 5.5, 0.38)
            branch(0.75, Dot(x: 27, y: -92), 5, 0.45)
            ink.crown(figure)
            ink.leaves(figure)
            ink.light(figure)
            ink.apples(figure)
        }
    }

    private mutating func crown(_ figure: Figure) {
        // Where each of its rounds is, its radius, and when it begins to fill.
        let rounds: [(place: Dot, radius: Double, start: Double)] = [ // swiftlint:disable:this large_tuple
            (Dot(x: -33, y: -80), 17, 0.5), (Dot(x: -22, y: -101), 18, 0.56), (Dot(x: 1, y: -113), 20, 0.62),
            (Dot(x: 24, y: -102), 18, 0.58), (Dot(x: 2, y: -89), 20, 0.54), (Dot(x: 34, y: -86), 14, 0.66),
            (Dot(x: -12, y: -78), 13, 0.6)
        ]
        for (index, round) in rounds.enumerated() {
            let full = pop(figure.life, round.start, round.start + 0.32), wind = sin(figure.time * 1.4 + Double(index) * 1.3)
            let middle = mix(Dot(x: 0, y: -70), round.place.moved(1.4 * wind, 0.9 * wind), min(1, full))
            if full > 0.02 { add(Form.oval(middle.x, middle.y, round.radius * 2 * full, round.radius * 2 * full)) }
        }
    }

    /// One by one round its crown, and a few on the low branch.
    private mutating func leaves(_ figure: Figure) {
        for index in 0..<22 {
            let part = Double(index) / 18, isLow = index >= 18
            let out = pop(figure.life + figure.age * 0.12, 0.8 + 0.5 * scatter(index), 1.1 + 0.5 * scatter(index))
            guard out > 0.02 else { continue }
            let round = (-212 + 244 * part + 9 * (scatter(index, 7) - 0.5)) * .pi / 180, deep = 0.93 + 0.1 * scatter(index, 8)
            let spot = isLow ? Dot(x: 36 + Double(index - 18) * 4.5, y: -53 - Double(index % 2))
                : Dot(x: 1 + 48 * deep * cos(round), y: -95 + 36 * deep * sin(round))
            let way = isLow ? (index % 2 == 0 ? -120.0 : 70) : round * 180 / .pi + 110 * (scatter(index, 9) - 0.5)
            let wind = 14 * sin(figure.time * 2.3 + Double(index) * 1.9)
            let shake = 30 * figure.leap * sin(figure.time * 30)
            at(spot, turn: way + wind + shake, across: out * 0.78, down: out * 0.78) { ink in
                ink.add(Form.round([Dot(x: -3, y: 0), Dot(x: 5, y: -4.6), Dot(x: 15, y: 0), Dot(x: 5, y: 4.6)]), fine: true)
            }
        }
    }

    /// The light comes through.
    private mutating func light(_ figure: Figure) {
        let spots = [Dot(x: -20, y: -92), Dot(x: 9, y: -104), Dot(x: 21, y: -88), Dot(x: -5, y: -81), Dot(x: -9, y: -114)]
        for (index, spot) in spots.enumerated() {
            let open = ease(figure.life, 0.8, 1) * (0.75 + 0.25 * sin(figure.time * 1.2 + Double(index) * 2))
            hole(Form.oval(spot.x, spot.y, 6 * open, 4.5 * open, turn: Double(index) * 40), 0.75)
        }
    }

    private mutating func apples(_ figure: Figure) {
        guard figure.bloom > 0.01 else { return }
        for (index, spot) in [Dot(x: -38, y: -60), Dot(x: -17, y: -56), Dot(x: 20, y: -67)].enumerated() {
            let ripe = pop(figure.bloom, 0.15 * Double(index), 0.6 + 0.15 * Double(index))
            let swing = 2 * sin(figure.time * 1.6 + Double(index))
            add(Form.limb(spot.moved(0, -10), spot.moved(swing * 0.5, -4), 1.8 * ripe), fine: true)
            add(Form.oval(spot.x + swing * 0.6, spot.y, 11 * ripe, 11 * ripe), fine: true)
        }
    }
}

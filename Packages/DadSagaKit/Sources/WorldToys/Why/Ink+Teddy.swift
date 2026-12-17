import SwiftUI

extension Ink {
    /// The teddy dances.
    mutating func bear(_ figure: Figure) {
        let grown = ease(figure.life, 0, 0.6), stand = max(grown * (1 - figure.seated), figure.hang)
        let dance = ease(figure.life, 0.45, 1) * (1 - figure.hang)
        let beat = figure.beat, much = 1 + 0.45 * figure.music
        // Eight beats of dance, and then it waves at the child for a while.
        let turn = (figure.ownTime / 7.5).truncatingRemainder(dividingBy: 1)
        let wave = dance * ease(turn, 0.6, 0.68) * (1 - ease(turn, 0.93, 1)) * (1 - figure.music * 0.6)
        let step = dance * (1 - wave) * (1 - 0.7 * figure.seated)
        let hip = Dot(x: step * 5 * sin(beat) * much, y: -12 - 22 * stand - step * 3.5 * abs(sin(beat)) * much)
        // Its trick is a pirouette in the air. A shadow turns by getting thin.
        let spin = cos(figure.trick * 2 * .pi)
        at(Dot(x: 0, y: -26 * figure.leap), across: abs(spin) < 0.12 ? (spin < 0 ? -0.12 : 0.12) : spin) { ink in
            for side in [-1.0, 1] {
                let lift = step * max(0, side * sin(beat)) * 10 * much + figure.leap * 5
                let foot = Dot(x: mix(side * 23, side * (10 + 3 * step), stand) + figure.legs * 0.3 * figure.hang, y: -6 - lift)
                let from = Dot(x: hip.x * 0.8 + side * 8, y: hip.y + 3)
                ink.add(Form.limb(from, foot, 14))
                ink.add(Form.oval(foot.x + side * 2, foot.y + 0.5, 18, 12.5))
            }
            ink.at(hip, turn: step * 7 * sin(beat + 0.4) * much - wave * 4) { ink in
                ink.add(Form.oval(0, -13, 34, 41))
                for side in [-1.0, 1] {
                    // Degrees out from hanging down.
                    let swinging = 95 + 42 * sin(beat * 2 + side * 0.9) * much
                    let waving = side > 0 ? 24.0 : 146 + 24 * sin(figure.time * 11)
                    var angle = mix(mix(38, 20, figure.hang), swinging, dance)
                    angle = mix(angle, waving, wave)
                    angle = mix(angle, 165, figure.leap)
                    let out = angle * .pi / 180, from = Dot(x: side * 11, y: -25)
                    ink.add(Form.limb(from, Dot(x: from.x + side * 23 * sin(out), y: from.y + 23 * cos(out)), 11.5))
                }
                ink.at(Dot(x: 0, y: -34), turn: step * 9 * sin(beat - 0.5) * much - wave * 9) { ink in
                    ink.add(Form.oval(0, -11, 38, 34))
                    for side in [-1.0, 1] {
                        ink.add(Form.oval(side * 14, -24, 15, 15))
                        ink.hole(Form.oval(side * 14, -24.5, 6, 6), 0.35 * grown)
                    }
                    ink.face(open: ease(figure.life, 0.6, 0.95), blink: figure.blink, look: -wave * 2)
                }
            }
        }
    }

    private mutating func face(open: Double, blink: Double, look: Double) {
        guard open > 0.02 else { return }
        for side in [-1.0, 1] { hole(Form.oval(side * 7 + look, -13, 4.2 * open, 4.8 * open * blink)) }
        let wide = 4.6 * open
        hole(.line(Path { path in
            path.move(to: Dot(x: look - wide, y: -6.6))
            path.addCurve(
                to: Dot(x: look + wide, y: -6.6), control1: Dot(x: look - wide * 0.6, y: -6.6 + 4.2 * open),
                control2: Dot(x: look + wide * 0.6, y: -6.6 + 4.2 * open)
            )
        }, 1.5 * open), 0.9)
    }
}

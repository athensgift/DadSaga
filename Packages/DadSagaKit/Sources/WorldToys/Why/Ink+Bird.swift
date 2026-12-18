import SwiftUI

extension Ink {
    /// His hands are a bird: two hands with their thumbs hooked, wings of fingers. `perched`: 1 a small bird at rest.
    mutating func bird(flap: Double, bend: Double, perched: Double, time: Double) {
        let open = 1 - perched
        for side in [-1.0, 1] {
            let shoulder = Dot(x: side * 4 * open, y: -2 * perched), turn = side * mix(-flap * 34 - 6, 74, perched)
            at(shoulder, turn: turn, across: side * mix(1, 0.34, perched), down: mix(1, 0.6, perched)) { ink in
                ink.add(Form.round([
                    Dot(x: 0, y: -9), Dot(x: 18, y: -14), Dot(x: 35, y: -12), Dot(x: 38, y: 2), Dot(x: 30, y: 13),
                    Dot(x: 12, y: 12)
                ]))
                for finger in 0..<4 {
                    let angle = (-13 + Double(finger) * 11 - bend * 17 * (1 - Double(finger) * 0.1)) * .pi / 180
                    let long = [31.0, 35, 32, 25][finger], from = Dot(x: 31 - Double(finger) * 1.6, y: -8 + Double(finger) * 6.2)
                    let tip = Dot(x: from.x + long * cos(angle), y: from.y + long * sin(angle))
                    let knuckle = Dot(x: from.x + long * 0.5 * cos(angle - 0.14), y: from.y + long * 0.5 * sin(angle - 0.14))
                    ink.add(Form.line([from, knuckle, tip], 8.6))
                }
            }
        }
        // The thumbs: its body, and its head over it.
        add(Form.oval(0, 2, mix(20, 19, perched), mix(22, 27, perched), turn: 24 * perched))
        add(Form.limb(Dot(x: 0, y: -2), Dot(x: mix(1, -6, perched), y: mix(-17, -15, perched)), 9))
        let head = Dot(x: mix(1, -7, perched), y: mix(-18, -16, perched) - perched * 1.2 * max(0, sin(time * 5)))
        add(Form.oval(head.x, head.y, mix(11, 14, perched), mix(11, 13, perched)))
        add(Form.polygon([head.moved(-3, -4), head.moved(mix(-13, -14, perched), 0), head.moved(-3, 3.5)]), fine: true)
        if perched > 0.02 {
            let tail = [Dot(x: 5, y: 6), Dot(x: 5 + 20 * perched, y: 14), Dot(x: 5 + 17 * perched, y: 19), Dot(x: 0, y: 12)]
            add(Form.polygon(tail), fine: true)
            hole(Form.oval(head.x - 2, head.y - 1.5, 3 * perched, 3 * perched))
        }
    }

    mutating func note(_ size: Double) {
        at(.zero, turn: 0, across: size, down: size) { ink in
            ink.add(Form.oval(-4, 6, 10, 7.5, turn: -20), fine: true)
            ink.add(Form.limb(Dot(x: 0, y: 5), Dot(x: 0, y: -13), 2.2), fine: true)
            ink.add(Form.line([Dot(x: 0, y: -13), Dot(x: 6, y: -8), Dot(x: 8, y: -2)], 2.8), fine: true)
        }
    }
}

import SwiftUI

extension Ink {
    /// The bucket sails.
    mutating func boat(_ figure: Figure) {
        let hull = ease(figure.life, 0, 0.6), sea = ease(figure.life, 0.4, 1) * ease(figure.free, 0.5, 1)
        let time = figure.time, tip = figure.leap * sin(figure.trick * 5 * .pi) * 15
        let rock = hull * (4.5 * sin(time * 1.7) + tip)
        at(Dot(x: hull * 4 * sin(time * 0.8), y: -hull * (3 + 2.5 * sin(time * 1.7 + 1.1)) * figure.free), turn: rock) { ink in
            let bucket = [
                Dot(x: -27, y: -42), Dot(x: 0, y: -42), Dot(x: 27, y: -42), Dot(x: 22, y: -18), Dot(x: 18, y: 0), Dot(x: 0, y: 0),
                Dot(x: -18, y: 0), Dot(x: -22, y: -18)
            ]
            let ship = [
                Dot(x: -56, y: -32), Dot(x: 0, y: -26), Dot(x: 54, y: -34), Dot(x: 44, y: -14), Dot(x: 28, y: -1),
                Dot(x: 0, y: 1), Dot(x: -28, y: -1), Dot(x: -46, y: -13)
            ]
            let shape = zip(bucket, ship).map { mix($0, $1, hull) }
            ink.add(Form.polygon(shape))
            ink.add(.line(Path { $0.addLines([shape[0], shape[1], shape[2]]) }, 5))
            ink.sail(figure)
            for (index, x) in [-26.0, -4, 18].enumerated() {
                let open = pop(figure.life, 0.6 + 0.1 * Double(index), 0.8 + 0.1 * Double(index))
                ink.hole(Form.oval(x, -16, 8 * open, 8 * open))
            }
        }
        guard sea > 0.01 else { return }
        fish(figure, sea)
        var water: [CGPoint] = []
        for index in 0...40 {
            let part = -1 + Double(index) / 20, x = part * 76 * sea, side = 1 - part * part
            water.append(Dot(x: x, y: 4 - sea * side.squareRoot() * (10 + (3.2 + 4 * figure.leap) * sin(x / 10 + time * 2.6))))
        }
        add(Form.polygon(water), fine: true)
    }

    /// The handle goes up and fills with wind.
    private mutating func sail(_ figure: Figure) {
        let time = figure.time, sail = ease(figure.life, 0.2, 0.85)
        let small = 1 - max(figure.load * 0.12, (1 - figure.free) * 0.3)
        let wind = sail * (3 + 2.5 * sin(time * 1.3)), count = 12
        let tipTop = Dot(x: 11, y: mix(-34, -124, small)), back = Dot(x: 13, y: -38)
        let front = Dot(x: mix(-36, 5, figure.load), y: mix(-34, -40, small))
        var outer: [CGPoint] = [], inner: [CGPoint] = []
        for index in 0...count {
            let part = Double(index) / Double(count), angle = .pi * (1 - part)
            let arch = Dot(x: 25 * cos(angle), y: -42 - 32 * sin(angle))
            let under = Dot(x: 22 * cos(angle), y: -42 - 28.5 * sin(angle))
            let cloth: CGPoint
            if part < 0.75 {
                let along = part / 0.75, belly = sin(along * .pi) * (9 + wind) * small
                cloth = mix(front, tipTop, along).moved(-belly * 0.8, -belly * 0.45)
            } else {
                cloth = mix(tipTop, back, (part - 0.75) / 0.25)
            }
            outer.append(mix(arch, cloth, sail))
            inner.append(mix(under, mix(front, back, part).moved(0, -sin(part * .pi) * 3 * small), sail))
        }
        add(Form.polygon(outer + inner.reversed()), fine: true)
        let mast = Dot(x: 17, y: -34)
        add(Form.limb(mast, Dot(x: 17, y: mix(-34, tipTop.y - 12, sail)), 3.4 * sail), fine: true)
        // A little flag.
        let flag = pop(figure.life, 0.75, 1) * figure.free, top = tipTop.y - 12
        add(Form.polygon([
            Dot(x: 17, y: top), Dot(x: 17 + 13 * flag, y: top + 3 + 2 * sin(time * 7)),
            Dot(x: 17 + 24 * flag, y: top + 4 + 4 * sin(time * 7 - 1)),
            Dot(x: 17 + 13 * flag, y: top + 9 + 2 * sin(time * 7 - 0.4)), Dot(x: 17, y: top + 11 * flag)
        ]), fine: true)
    }

    /// Every so often somebody else leaps out of the sea.
    private mutating func fish(_ figure: Figure, _ sea: Double) {
        let wait = 6.5, turn = (figure.ownTime + 4.5).truncatingRemainder(dividingBy: wait), part = turn / 1.15
        guard part < 1, figure.ownTime > 1, sea > 0.9 else { return }
        let isLeft = Int((figure.ownTime + 4.5) / wait) % 2 == 0, side = isLeft ? -1.0 : 1
        at(Dot(x: side * 58, y: 6), across: side) { ink in
            ink.at(Dot(x: -11 + 22 * part, y: -sin(part * .pi) * 68 + 6), turn: -62 + 124 * part) { ink in
                ink.add(Form.oval(0, 0, 22, 11))
                ink.add(Form.polygon([Dot(x: -8, y: 0), Dot(x: -18, y: -7), Dot(x: -15, y: 0), Dot(x: -18, y: 7)]), fine: true)
                ink.hole(Form.oval(6, -1.5, 2.6, 2.6))
            }
        }
    }
}

import SwiftUI

extension Ink {
    /// How high the trunk is, 0 to 1: it calls every few seconds, and for its trick.
    static func trunk(_ figure: Figure) -> Double {
        let turn = (figure.ownTime / 5.2).truncatingRemainder(dividingBy: 1)
        let trick = ease(figure.trick, 0, 0.3) * (1 - ease(figure.trick, 0.7, 1))
        return max(ease(turn, 0.28, 0.42) * (1 - ease(turn, 0.72, 0.9)), trick)
    }

    /// Where its notes come out, from its foot.
    static let trunkEnd = CGPoint(x: -62, y: -104)

    /// The music box's handle is a trunk.
    mutating func elephant(_ figure: Figure) {
        let body = ease(figure.life, 0, 0.6), tall = ease(figure.life, 0.1, 0.6)
        let beat = figure.beat, walk = ease(figure.life, 0.7, 1)
        let bob = walk * 1.6 * abs(sin(beat)) + 7 * figure.leap * walk
        for (index, x) in [-13.0, 4, 17, 33].enumerated() {
            let step = walk * 4 * sin(beat + (index % 2 == 0 ? 0 : .pi))
            let from = Dot(x: mix(x * 0.55, x, tall), y: -10 - 18 * tall - bob)
            let lift = walk * max(0, sin(beat + (index % 2 == 0 ? 1.5 : 4.6))) * 3.5
            add(Form.limb(from, Dot(x: from.x + step, y: -5.5 - lift - bob * 0.3), 11.5))
        }
        let turn = walk * 1.8 * sin(beat)
        at(Dot(x: 0, y: -bob), turn: turn) { ink in
            var shape: [CGPoint] = []
            for index in 0..<32 {
                let angle = Double(index) / 32 * 2 * .pi, across = cos(angle), down = sin(angle)
                let reach = 1 / max(abs(across) / 25, abs(down) / 18)
                let box = Dot(x: across * reach, y: -18 + down * reach)
                shape.append(mix(box, Dot(x: 10 + across * 37, y: -50 + down * 27), body))
            }
            ink.add(Form.polygon(shape))
            ink.elephantsHead(figure)
            let wag = walk * 8 * sin(beat * 2)
            let grown = [Dot(x: 38, y: -52), Dot(x: 48, y: -46), Dot(x: 52 + wag, y: -28)]
            let tail = grown.map { mix(Dot(x: 12, y: -24), $0, tall) }
            ink.add(Form.line(tail, 3.4), fine: true)
            ink.add(Form.oval(tail[2].x, tail[2].y, 7 * tall, 9 * tall), fine: true)
        }
    }

    /// With its trunk and its ear.
    private mutating func elephantsHead(_ figure: Figure) {
        let beat = figure.beat, walk = ease(figure.life, 0.7, 1), head = ease(figure.life, 0.1, 0.7)
        let raised = head * Self.trunk(figure), nod = walk * 2 * sin(beat * 2)
        let skull = mix(Dot(x: -10, y: -22), Dot(x: -29, y: -66 + nod - 3 * raised), head)
        add(Form.oval(skull.x, skull.y, mix(16, 39, head), mix(16, 37, head)))
        // The trunk hangs and sways, or goes up to call.
        let swing = walk * 5 * sin(figure.time * 1.7)
        let hanging = [Dot(x: -40, y: -62), Dot(x: -52, y: -50), Dot(x: -54 + swing * 0.4, y: -32), Dot(x: -60 + swing, y: -17)]
        let call = Self.trunkEnd.moved(0, 2 * sin(figure.time * 9))
        let calling = [Dot(x: -40, y: -66), Dot(x: -56, y: -66), Dot(x: -66, y: -82), call]
        let handle = [Dot(x: -20, y: -19), Dot(x: -30, y: -19), Dot(x: -38, y: -19.5), Dot(x: -46, y: -20)]
        let line = (0..<4).map { mix(handle[$0], mix(hanging[$0], calling[$0], raised), head) }
        add(Form.line(line, mix(4.5, 7.5, head)))
        add(Form.line(Array(line.prefix(3)), mix(4.5, 11, head)))
        add(Form.oval(line[3].x, line[3].y, mix(13, 8, head), mix(13, 8, head)))
        // The ear fans, with the light round its edge.
        let fan = walk * (8 * sin(beat * 2 + 0.6) + 22 * figure.leap * sin(figure.time * 24))
        at(Dot(x: skull.x + 7, y: skull.y - 4), turn: fan, across: head, down: head) { ink in
            ink.add(Form.oval(8, 3, 27, 37, turn: -10))
            let edge = [Dot(x: 2, y: -15), Dot(x: 15, y: -14), Dot(x: 21, y: 1), Dot(x: 16, y: 16), Dot(x: 6, y: 20)]
            ink.hole(Form.line(edge, 2), walk * 0.8)
        }
        let open = ease(figure.life, 0.65, 0.95)
        hole(Form.oval(skull.x - 8, skull.y - 3, 5 * open, 5.4 * open * figure.blink))
    }
}

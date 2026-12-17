import SwiftUI

/// What a shadow is made of, gathered in the wall's own units. `soft` parts run together like ink, `fine` ones stay thin, and
/// through `holes` the light comes again.
struct Ink {
    enum Part { case fill(Path), line(Path, Double) }

    var soft: [Part] = [], fine: [Part] = []
    var holes: [(Part, Double)] = []
    var place = CGAffineTransform.identity

    private var size: Double { abs(place.a * place.d - place.b * place.c).squareRoot() }

    private func placed(_ part: Part) -> Part {
        switch part {
        case .fill(let path): .fill(path.applying(place))
        case let .line(path, width): .line(path.applying(place), width * size)
        }
    }

    mutating func add(_ part: Part, fine isFine: Bool = false) {
        if isFine { fine.append(placed(part)) } else { soft.append(placed(part)) }
    }

    mutating func hole(_ part: Part, _ opacity: Double = 1) {
        if opacity > 0.01 { holes.append((placed(part), opacity)) }
    }

    /// Draws with the ink moved, turned about `pivot` and sized, and puts it back.
    mutating func at(_ point: CGPoint, turn: Double = 0, across: Double = 1, down: Double = 1, _ draw: (inout Ink) -> Void) {
        let before = place
        place = CGAffineTransform(translationX: point.x, y: point.y).rotated(by: turn * .pi / 180).scaledBy(x: across, y: down)
            .concatenating(place)
        draw(&self)
        place = before
    }
}

enum Form {
    static func oval(_ x: Double, _ y: Double, _ width: Double, _ height: Double, turn: Double = 0) -> Ink.Part {
        let path = Path(ellipseIn: CGRect(x: -width / 2, y: -height / 2, width: width, height: height))
        return .fill(path.applying(CGAffineTransform(translationX: x, y: y).rotated(by: turn * .pi / 180)))
    }

    /// A soft line through its points.
    static func line(_ points: [CGPoint], _ width: Double) -> Ink.Part { .line(curve(points, isClosed: false), width) }

    static func limb(_ from: CGPoint, _ to: CGPoint, _ width: Double) -> Ink.Part {
        .line(Path { $0.addLines([from, to]) }, width)
    }

    static func polygon(_ points: [CGPoint]) -> Ink.Part {
        .fill(Path {
            $0.addLines(points)
            $0.closeSubpath()
        })
    }

    static func round(_ points: [CGPoint]) -> Ink.Part { .fill(curve(points, isClosed: true)) }

    static func curve(_ points: [CGPoint], isClosed: Bool) -> Path {
        let count = points.count
        func point(_ index: Int) -> CGPoint { isClosed ? points[(index + count) % count] : points[min(count - 1, max(0, index))] }
        return Path { path in
            path.move(to: points[0])
            for index in 0..<(isClosed ? count : count - 1) {
                let before = point(index - 1), from = point(index), to = point(index + 1), after = point(index + 2)
                path.addCurve(
                    to: to, control1: CGPoint(x: from.x + (to.x - before.x) / 6, y: from.y + (to.y - before.y) / 6),
                    control2: CGPoint(x: to.x - (after.x - from.x) / 6, y: to.y - (after.y - from.y) / 6)
                )
            }
            if isClosed { path.closeSubpath() }
        }
    }
}

/// One shadow's moment. `life` 0 is the toy's own shadow and 1 the creature; everything between is drawn too.
struct Figure {
    var life = 0.0
    var time = 0.0
    /// The room's one beat, in radians.
    var beat = 0.0
    /// Seconds since it came alive.
    var age = 0.0
    /// 0 to 1 while it does its trick.
    var trick = 0.0
    /// How hard it dances: more with music.
    var music = 0.0
    /// 1 while it stands by itself, 0 aboard another.
    var free = 1.0
    /// How much of it is taken by somebody aboard.
    var load = 0.0
    /// 1 as it hangs from a finger.
    var hang = 0.0
    /// Others near it: the tree bears apples.
    var bloom = 0.0
    var legs = 0.0
    /// 1 as it sits on a branch.
    var seated = 0.0

    /// Once up and down with the trick.
    var leap: Double { sin(trick * .pi) }
    var blink: Double { (time + 1.3).truncatingRemainder(dividingBy: 3.7) < 0.15 ? 0.15 : 1 }
}

private typealias P = CGPoint

/// Every figure stands with the middle of its foot at zero, as its toy does.
extension Ink {
    mutating func draw(_ prop: Prop, _ figure: Figure) {
        switch prop {
        case .teddy: bear(figure)
        case .bucket: boat(figure)
        case .stick: tree(figure)
        case .box: elephant(figure)
        case .ball: balloon(figure)
        }
    }

    // MARK: The teddy dances

    private mutating func bear(_ figure: Figure) {
        let up = ease(figure.life, 0, 0.6), stand = max(up * (1 - figure.seated), figure.hang), dance = ease(figure.life, 0.45, 1) * (1 - figure.hang)
        let beat = figure.beat, much = 1 + 0.45 * figure.music
        // Eight beats of dance, and then it waves at the child for a while.
        let turn = (figure.age / 7.5).truncatingRemainder(dividingBy: 1)
        let wave = dance * ease(turn, 0.6, 0.68) * (1 - ease(turn, 0.93, 1)) * (1 - figure.music * 0.6)
        let step = dance * (1 - wave) * (1 - 0.7 * figure.seated)
        let hip = P(x: step * 5 * sin(beat) * much, y: -12 - 22 * stand - step * 3.5 * abs(sin(beat)) * much)
        // Its trick is a pirouette in the air. A shadow turns by getting thin.
        let spin = cos(figure.trick * 2 * .pi)
        at(P(x: 0, y: -26 * figure.leap), across: abs(spin) < 0.12 ? (spin < 0 ? -0.12 : 0.12) : spin) { ink in
            for side in [-1.0, 1] {
                let lift = step * max(0, side * sin(beat)) * 10 * much + figure.leap * 5
                let foot = P(x: mix(side * 23, side * (10 + 3 * step), stand) + figure.legs * 0.3 * figure.hang, y: -6 - lift)
                let from = P(x: hip.x * 0.8 + side * 8, y: hip.y + 3)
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
                    let out = angle * .pi / 180, from = P(x: side * 11, y: -25)
                    ink.add(Form.limb(from, P(x: from.x + side * 23 * sin(out), y: from.y + 23 * cos(out)), 11.5))
                }
                ink.at(P(x: 0, y: -34), turn: step * 9 * sin(beat - 0.5) * much - wave * 9) { ink in
                    ink.add(Form.oval(0, -11, 38, 34))
                    for side in [-1.0, 1] {
                        ink.add(Form.oval(side * 14, -24, 15, 15))
                        ink.hole(Form.oval(side * 14, -24.5, 6, 6), 0.35 * up)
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
            path.move(to: P(x: look - wide, y: -6.6))
            path.addCurve(to: P(x: look + wide, y: -6.6), control1: P(x: look - wide * 0.6, y: -6.6 + 4.2 * open),
                          control2: P(x: look + wide * 0.6, y: -6.6 + 4.2 * open))
        }, 1.5 * open), 0.9)
    }

    // MARK: The bucket sails

    private mutating func boat(_ figure: Figure) {
        let hull = ease(figure.life, 0, 0.6), sail = ease(figure.life, 0.2, 0.85), sea = ease(figure.life, 0.4, 1) * ease(figure.free, 0.5, 1)
        let time = figure.time, tip = figure.leap * sin(figure.trick * 5 * .pi) * 15
        let rock = hull * (4.5 * sin(time * 1.7) + tip)
        at(P(x: hull * 4 * sin(time * 0.8), y: -hull * (3 + 2.5 * sin(time * 1.7 + 1.1)) * figure.free), turn: rock) { ink in
            let bucket = [P(x: -27, y: -42), P(x: 0, y: -42), P(x: 27, y: -42), P(x: 22, y: -18), P(x: 18, y: 0), P(x: 0, y: 0),
                          P(x: -18, y: 0), P(x: -22, y: -18)]
            let ship = [P(x: -56, y: -32), P(x: 0, y: -26), P(x: 54, y: -34), P(x: 44, y: -14), P(x: 28, y: -1), P(x: 0, y: 1),
                        P(x: -28, y: -1), P(x: -46, y: -13)]
            let shape = zip(bucket, ship).map { mix($0, $1, hull) }
            ink.add(Form.polygon(shape))
            ink.add(.line(Path { $0.addLines([shape[0], shape[1], shape[2]]) }, 5))
            // The handle goes up and fills with wind.
            let small = 1 - max(figure.load * 0.12, (1 - figure.free) * 0.3)
            let wind = sail * (3 + 2.5 * sin(time * 1.3)), count = 12
            let tipTop = P(x: 11, y: mix(-34, -124, small)), front = P(x: mix(-36, 5, figure.load), y: mix(-34, -40, small)), back = P(x: 13, y: -38)
            var outer: [CGPoint] = [], inner: [CGPoint] = []
            for index in 0...count {
                let part = Double(index) / Double(count), angle = .pi * (1 - part)
                let arch = P(x: 25 * cos(angle), y: -42 - 32 * sin(angle)), under = P(x: 22 * cos(angle), y: -42 - 28.5 * sin(angle))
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
            ink.add(Form.polygon(outer + inner.reversed()), fine: true)
            let mast = P(x: 17, y: -34)
            ink.add(Form.limb(mast, P(x: 17, y: mix(-34, tipTop.y - 12, sail)), 3.4 * sail), fine: true)
            // A little flag.
            let flag = pop(figure.life, 0.75, 1) * figure.free, top = tipTop.y - 12
            ink.add(Form.polygon([
                P(x: 17, y: top), P(x: 17 + 13 * flag, y: top + 3 + 2 * sin(time * 7)), P(x: 17 + 24 * flag, y: top + 4 + 4 * sin(time * 7 - 1)),
                P(x: 17 + 13 * flag, y: top + 9 + 2 * sin(time * 7 - 0.4)), P(x: 17, y: top + 11 * flag)
            ]), fine: true)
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
            water.append(P(x: x, y: 4 - sea * side.squareRoot() * (10 + (3.2 + 4 * figure.leap) * sin(x / 10 + time * 2.6))))
        }
        add(Form.polygon(water), fine: true)
    }

    /// Every so often somebody else leaps out of the sea.
    private mutating func fish(_ figure: Figure, _ sea: Double) {
        let wait = 6.5, turn = (figure.age + 4.5).truncatingRemainder(dividingBy: wait), part = turn / 1.15
        guard part < 1, figure.age > 1, sea > 0.9 else { return }
        let isLeft = Int((figure.age + 4.5) / wait) % 2 == 0, side = isLeft ? -1.0 : 1
        at(P(x: side * 58, y: 6), across: side) { ink in
            ink.at(P(x: -11 + 22 * part, y: -sin(part * .pi) * 68 + 6), turn: -62 + 124 * part) { ink in
                ink.add(Form.oval(0, 0, 22, 11))
                ink.add(Form.polygon([P(x: -8, y: 0), P(x: -18, y: -7), P(x: -15, y: 0), P(x: -18, y: 7)]), fine: true)
                ink.hole(Form.oval(6, -1.5, 2.6, 2.6))
            }
        }
    }

    // MARK: The stick grows

    private mutating func tree(_ figure: Figure) {
        let rise = ease(figure.life, 0, 0.45), grow = ease(figure.life, 0.15, 0.7), time = figure.time
        let sway = rise * (1.6 * sin(time * 1.1) + figure.leap * 5 * sin(figure.trick * 8 * .pi))
        let angle = -90 * rise * .pi / 180, length = mix(54, 84, grow), base = mix(P(x: -27, y: -6), P(x: 0, y: -2), rise)
        let top = P(x: base.x + cos(angle) * length, y: base.y + sin(angle) * length)
        at(.zero, turn: sway) { ink in
            ink.add(Form.limb(base, mix(base, top, 0.55), mix(12, 14, grow)))
            ink.add(Form.limb(base, top, mix(12, 9, grow)))
            // Its roots.
            ink.add(Form.round([
                P(x: base.x - 5, y: -16 * grow), P(x: base.x - 19 * grow, y: 2), P(x: base.x, y: 1), P(x: base.x + 19 * grow, y: 2),
                P(x: base.x + 5, y: -16 * grow)
            ]))
            func branch(_ height: Double, _ end: CGPoint, _ width: Double, _ start: Double) {
                let out = ease(figure.life, start, start + 0.35), from = mix(base, top, height)
                let middle = P(x: (from.x + end.x) / 2, y: (from.y + end.y) / 2 + 5)
                ink.add(Form.line([from, mix(from, middle, out), mix(from, end, out)], width * (0.35 + 0.65 * out)))
            }
            // Low on the right is a branch to sit on.
            branch(0.42, P(x: 46, y: -54), 6.5, 0.3)
            branch(0.5, P(x: -34, y: -72), 5.5, 0.38)
            branch(0.75, P(x: 27, y: -92), 5, 0.45)
            let crown: [(Double, Double, Double, Double)] = [
                (-33, -80, 17, 0.5), (-22, -101, 18, 0.56), (1, -113, 20, 0.62), (24, -102, 18, 0.58), (2, -89, 20, 0.54),
                (34, -86, 14, 0.66), (-12, -78, 13, 0.6)
            ]
            for (index, leafy) in crown.enumerated() {
                let full = pop(figure.life, leafy.3, leafy.3 + 0.32), wind = sin(time * 1.4 + Double(index) * 1.3)
                let from = P(x: 0, y: -70)
                let at = mix(from, P(x: leafy.0 + 1.4 * wind, y: leafy.1 + 0.9 * wind), min(1, full))
                if full > 0.02 { ink.add(Form.oval(at.x, at.y, leafy.2 * 2 * full, leafy.2 * 2 * full)) }
            }
            ink.leaves(figure)
        }
    }

    /// One by one round its crown, and a few on the low branch.
    private mutating func leaves(_ figure: Figure) {
        for index in 0..<22 {
            let part = Double(index) / 18, isLow = index >= 18
            let out = pop(figure.life + figure.age * 0.12, 0.8 + 0.5 * scatter(index), 1.1 + 0.5 * scatter(index))
            guard out > 0.02 else { continue }
            let round = (-212 + 244 * part + 9 * (scatter(index, 7) - 0.5)) * .pi / 180, deep = 0.93 + 0.1 * scatter(index, 8)
            let spot = isLow ? P(x: 36 + Double(index - 18) * 4.5, y: -53 - Double(index % 2))
                : P(x: 1 + 48 * deep * cos(round), y: -95 + 36 * deep * sin(round))
            let way = isLow ? (index % 2 == 0 ? -120.0 : 70) : round * 180 / .pi + 110 * (scatter(index, 9) - 0.5)
            at(spot, turn: way + 14 * sin(figure.time * 2.3 + Double(index) * 1.9) + 30 * figure.leap * sin(figure.time * 30), across: out * 0.78, down: out * 0.78) { ink in
                ink.add(Form.round([P(x: -3, y: 0), P(x: 5, y: -4.6), P(x: 15, y: 0), P(x: 5, y: 4.6)]), fine: true)
            }
        }
        // The light comes through.
        for (index, spot) in [P(x: -20, y: -92), P(x: 9, y: -104), P(x: 21, y: -88), P(x: -5, y: -81), P(x: -9, y: -114)].enumerated() {
            let open = ease(figure.life, 0.8, 1) * (0.75 + 0.25 * sin(figure.time * 1.2 + Double(index) * 2))
            hole(Form.oval(spot.x, spot.y, 6 * open, 4.5 * open, turn: Double(index) * 40), 0.75)
        }
        guard figure.bloom > 0.01 else { return }
        for (index, spot) in [P(x: -38, y: -60), P(x: -17, y: -56), P(x: 20, y: -67)].enumerated() {
            let ripe = pop(figure.bloom, 0.15 * Double(index), 0.6 + 0.15 * Double(index)), swing = 2 * sin(figure.time * 1.6 + Double(index))
            add(Form.limb(P(x: spot.x, y: spot.y - 10), P(x: spot.x + swing * 0.5, y: spot.y - 4), 1.8 * ripe), fine: true)
            add(Form.oval(spot.x + swing * 0.6, spot.y, 11 * ripe, 11 * ripe), fine: true)
        }
    }

    // MARK: The music box's handle is a trunk

    /// How high the trunk is, 0 to 1: it calls every few seconds, and for its trick.
    static func trunk(_ figure: Figure) -> Double {
        let turn = (figure.age / 5.2).truncatingRemainder(dividingBy: 1)
        return max(ease(turn, 0.28, 0.42) * (1 - ease(turn, 0.72, 0.9)), ease(figure.trick, 0, 0.3) * (1 - ease(figure.trick, 0.7, 1)))
    }

    /// Where its notes come out, from its foot.
    static let trunkEnd = CGPoint(x: -62, y: -104)

    private mutating func elephant(_ figure: Figure) {
        let body = ease(figure.life, 0, 0.6), head = ease(figure.life, 0.1, 0.7), tall = ease(figure.life, 0.1, 0.6)
        let beat = figure.beat, walk = ease(figure.life, 0.7, 1), raised = head * Self.trunk(figure), time = figure.time
        let bob = walk * 1.6 * abs(sin(beat)) + 7 * figure.leap * walk
        for (index, x) in [-13.0, 4, 17, 33].enumerated() {
            let step = walk * 4 * sin(beat + (index % 2 == 0 ? 0 : .pi))
            let from = P(x: mix(x * 0.55, x, tall), y: -10 - 18 * tall - bob)
            add(Form.limb(from, P(x: from.x + step, y: -5.5 - walk * max(0, sin(beat + (index % 2 == 0 ? 1.5 : 4.6))) * 3.5 - bob * 0.3), 11.5))
        }
        let turn = walk * 1.8 * sin(beat)
        at(P(x: 0, y: -bob), turn: turn) { ink in
            var shape: [CGPoint] = []
            for index in 0..<32 {
                let angle = Double(index) / 32 * 2 * .pi, across = cos(angle), down = sin(angle)
                let reach = 1 / max(abs(across) / 25, abs(down) / 18)
                shape.append(mix(P(x: across * reach, y: -18 + down * reach), P(x: 10 + across * 37, y: -50 + down * 27), body))
            }
            ink.add(Form.polygon(shape))
            let nod = walk * 2 * sin(beat * 2), skull = mix(P(x: -10, y: -22), P(x: -29, y: -66 + nod - 3 * raised), head)
            ink.add(Form.oval(skull.x, skull.y, mix(16, 39, head), mix(16, 37, head)))
            // The trunk hangs and sways, or goes up to call.
            let swing = walk * 5 * sin(time * 1.7)
            let hanging = [P(x: -40, y: -62), P(x: -52, y: -50), P(x: -54 + swing * 0.4, y: -32), P(x: -60 + swing, y: -17)]
            let calling = [P(x: -40, y: -66), P(x: -56, y: -66), P(x: -66, y: -82), Self.trunkEnd.moved(0, 2 * sin(time * 9))]
            let handle = [P(x: -20, y: -19), P(x: -30, y: -19), P(x: -38, y: -19.5), P(x: -46, y: -20)]
            let line = (0..<4).map { mix(handle[$0], mix(hanging[$0], calling[$0], raised), head) }
            ink.add(Form.line(line, mix(4.5, 7.5, head)))
            ink.add(Form.line(Array(line.prefix(3)), mix(4.5, 11, head)))
            ink.add(Form.oval(line[3].x, line[3].y, mix(13, 8, head), mix(13, 8, head)))
            // The ear fans, with the light round its edge.
            let fan = walk * (8 * sin(beat * 2 + 0.6) + 22 * figure.leap * sin(time * 24))
            ink.at(P(x: skull.x + 7, y: skull.y - 4), turn: fan, across: head, down: head) { ink in
                ink.add(Form.oval(8, 3, 27, 37, turn: -10))
                ink.hole(Form.line([P(x: 2, y: -15), P(x: 15, y: -14), P(x: 21, y: 1), P(x: 16, y: 16), P(x: 6, y: 20)], 2), walk * 0.8)
            }
            let open = ease(figure.life, 0.65, 0.95)
            ink.hole(Form.oval(skull.x - 8, skull.y - 3, 5 * open, 5.4 * open * figure.blink))
            let wag = walk * 8 * sin(beat * 2)
            let tail = [P(x: 38, y: -52), P(x: 48, y: -46), P(x: 52 + wag, y: -28)].map { mix(P(x: 12, y: -24), $0, tall) }
            ink.add(Form.line(tail, 3.4), fine: true)
            ink.add(Form.oval(tail[2].x, tail[2].y, 7 * tall, 9 * tall), fine: true)
        }
    }

    // MARK: The ball flies

    /// How high over its foot the balloon's basket floats.
    static func hover(_ figure: Figure) -> Double {
        ease(figure.life, 0.1, 1) * (16 + 5 * sin(figure.time * 1.2) + 22 * figure.leap * (1 - 0.5 * figure.load) + 22 * figure.load)
    }

    private mutating func balloon(_ figure: Figure) {
        let fill = ease(figure.life, 0, 0.75), open = ease(figure.life, 0.3, 0.9), time = figure.time
        let drift = fill * 2.6 * sin(time * 0.9)
        at(P(x: fill * 6 * sin(time * 0.6), y: -Self.hover(figure)), turn: drift) { ink in
            let middle = mix(-22, -118, fill), size = mix(22, 42, fill) * (1 + 0.1 * figure.leap)
            let cloth = (0..<36).map { index in
                let angle = Double(index) / 36 * 2 * .pi, down = sin(angle), low = max(0, down) * fill
                return P(x: cos(angle) * size * (1 - 0.5 * low * low * low), y: middle + down * size * (1 + 0.28 * low))
            }
            ink.add(Form.polygon(cloth))
            let mouth = middle + size * mix(0.4, 1.2, open), floor = mix(middle + 12, -8, open), wide = mix(6, 15, open) * (1 + 0.5 * figure.load)
            for side in [-1.0, 0, 1] {
                ink.add(Form.limb(P(x: side * 11 * open, y: mouth), P(x: side * wide, y: floor - 13), 2), fine: true)
            }
            ink.add(Form.polygon([
                P(x: -wide, y: floor - 16), P(x: wide, y: floor - 16), P(x: wide * 0.8, y: floor + 3), P(x: -wide * 0.8, y: floor + 3)
            ]))
            ink.add(Form.limb(P(x: -wide, y: floor - 16), P(x: wide, y: floor - 16), 4 * open), fine: true)
            // Its seams let the light through.
            for side in [-1.0, 1] {
                let seam = [0.0, 0.25, 0.5, 0.75, 1].map { part in
                    P(x: side * sin(part * .pi * 0.86 + 0.2) * size * 0.42, y: middle - size * 0.93 + part * size * 1.98)
                }
                ink.hole(Form.line(seam, 2 * open), open * 0.75)
            }
        }
    }

    // MARK: His hands are a bird

    /// Two hands with their thumbs hooked, wings of fingers. `perched`: 1 a small bird at rest.
    mutating func bird(flap: Double, bend: Double, perched: Double, time: Double) {
        let open = 1 - perched
        for side in [-1.0, 1] {
            at(P(x: side * 4 * open, y: -2 * perched), turn: side * mix(-flap * 34 - 6, 74, perched), across: side * mix(1, 0.34, perched), down: mix(1, 0.6, perched)) { ink in
                ink.add(Form.round([P(x: 0, y: -9), P(x: 18, y: -14), P(x: 35, y: -12), P(x: 38, y: 2), P(x: 30, y: 13), P(x: 12, y: 12)]))
                for finger in 0..<4 {
                    let angle = (-13 + Double(finger) * 11 - bend * 17 * (1 - Double(finger) * 0.1)) * .pi / 180
                    let long = [31.0, 35, 32, 25][finger], from = P(x: 31 - Double(finger) * 1.6, y: -8 + Double(finger) * 6.2)
                    let tip = P(x: from.x + long * cos(angle), y: from.y + long * sin(angle))
                    let knuckle = P(x: from.x + long * 0.5 * cos(angle - 0.14), y: from.y + long * 0.5 * sin(angle - 0.14))
                    ink.add(Form.line([from, knuckle, tip], 8.6))
                }
            }
        }
        // The thumbs: its body, and its head over it.
        add(Form.oval(0, 2, mix(20, 19, perched), mix(22, 27, perched), turn: 24 * perched))
        add(Form.limb(P(x: 0, y: -2), P(x: mix(1, -6, perched), y: mix(-17, -15, perched)), 9))
        let head = P(x: mix(1, -7, perched), y: mix(-18, -16, perched) - perched * 1.2 * max(0, sin(time * 5)))
        add(Form.oval(head.x, head.y, mix(11, 14, perched), mix(11, 13, perched)))
        add(Form.polygon([head.moved(-3, -4), head.moved(mix(-13, -14, perched), 0), head.moved(-3, 3.5)]), fine: true)
        if perched > 0.02 {
            add(Form.polygon([P(x: 5, y: 6), P(x: 5 + 20 * perched, y: 14), P(x: 5 + 17 * perched, y: 19), P(x: 0, y: 12)]), fine: true)
            hole(Form.oval(head.x - 2, head.y - 1.5, 3 * perched, 3 * perched))
        }
    }

    mutating func note(_ size: Double) {
        at(.zero, turn: 0, across: size, down: size) { ink in
            ink.add(Form.oval(-4, 6, 10, 7.5, turn: -20), fine: true)
            ink.add(Form.limb(P(x: 0, y: 5), P(x: 0, y: -13), 2.2), fine: true)
            ink.add(Form.line([P(x: 0, y: -13), P(x: 6, y: -8), P(x: 8, y: -2)], 2.8), fine: true)
        }
    }
}

extension CGPoint {
    func moved(_ across: Double, _ down: Double) -> CGPoint { CGPoint(x: x + across, y: y + down) }
}

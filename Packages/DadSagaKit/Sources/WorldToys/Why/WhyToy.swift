#if os(iOS)
import HeroArt
import SwiftUI

struct WhyToy: View {
    let cast: WhyCast
    @State private var theatre = Theatre()

    var body: some View {
        ToyScreen(toy: theatre, height: 1, place: { Room($1).place($0) }) { stage in
            RoomBackdrop(room: Room(stage.size)).equatable()
        } picture: { stage in
            TheatreNight(cast: cast, theatre: theatre, room: Room(stage.size))
                .onChange(of: stage.size, initial: true) { if stage.width > 0 { theatre.room = Room(stage.size) } }
        } front: {
            EmptyView()
        }
        .background(Color(hex: 0x171733))
    }
}

/// Back to front: the shadows on the wall, the child, its bed, and the toys with the light.
private struct TheatreNight: View {
    let cast: WhyCast
    let theatre: Theatre
    let room: Room

    var body: some View {
        ZStack {
            Wall(theatre: theatre, room: room)
            Child(cast: cast, theatre: theatre, room: room)
            Bed(room: room).equatable()
            Floor(theatre: theatre, room: room)
        }
        .allowsHitTesting(false)
    }
}

private struct Child: View {
    let cast: WhyCast
    let theatre: Theatre
    let room: Room

    var body: some View {
        WhyToyChild(cast: cast, pose: theatre.scene.child)
            .scaleEffect(1.7 * room.scale)
            .position(x: room.seat.x * room.scale, y: (room.seat.y - room.top) * room.scale)
    }
}

// MARK: - The wall

private struct Wall: View {
    let theatre: Theatre
    let room: Room

    var body: some View {
        let scene = theatre.scene
        RoomCanvas(room: room) { context in
            context.clip(to: Path(CGRect(x: -10, y: room.top - 10, width: room.width + 20, height: Room.wall - room.top + 10)))
            // Who rides is one shadow with its host.
            var inks: [Int: Ink] = [:], order: [Int] = []
            for prop in [Prop.ball, .stick, .bucket, .box, .teddy] {
                let piece = scene.pieces[prop.rawValue]
                guard piece.light > 0.01 else { continue }
                if inks[piece.group] == nil { order.append(piece.group) }
                var ink = inks[piece.group] ?? Ink()
                let give = piece.give * 0.7
                // It turns about where he holds it, or about its foot.
                let held = -64 * piece.figure.hang
                ink.at(piece.shadow, turn: 0, across: piece.size * (1 - give), down: piece.size * (1 + give)) { ink in
                    ink.at(CGPoint(x: 0, y: held), turn: piece.tilt) { ink in
                        ink.at(CGPoint(x: 0, y: -held)) { $0.draw(prop, piece.figure) }
                    }
                }
                inks[piece.group] = ink
            }
            for group in order { paint(inks[group] ?? Ink(), scene.pieces[group].light, context) }
            var air = Ink()
            for mark in scene.marks { add(mark, &air) }
            for bird in scene.birds {
                air.at(bird.place, turn: bird.turn, across: bird.size, down: bird.size) {
                    $0.bird(flap: bird.flap, bend: -cos(bird.bend * 2 * .pi) * (1 - bird.perched), perched: bird.perched, time: scene.time)
                }
            }
            paint(air, 1, context)
            if let hint = scene.hint, hint.place.y < Room.wall { ring(hint, context) }
        }
    }

    private func add(_ mark: Mark, _ ink: inout Ink) {
        let size = mark.size * min(1, mark.age * 7) * min(1, (1 - mark.part) * 3.5)
        switch mark.kind {
        case .leaf:
            ink.at(mark.place, turn: 50 * sin(mark.age * 3.4 + mark.speed.dx) + mark.speed.dx * 6, across: size, down: size) {
                $0.add(Form.round([CGPoint(x: -7, y: 0), CGPoint(x: 1, y: -4.6), CGPoint(x: 10, y: 0), CGPoint(x: 1, y: 4.6)]), fine: true)
            }
        case .drop: ink.at(mark.place) { $0.add(Form.oval(0, 0, 5.5 * size, 6.5 * size), fine: true) }
        case .note: ink.at(mark.place, turn: 12 * sin(mark.age * 4)) { $0.note(size) }
        }
    }

    /// One dark for all of a shadow, its edge a little soft.
    private func paint(_ ink: Ink, _ light: Double, _ context: GraphicsContext) {
        guard !ink.soft.isEmpty || !ink.fine.isEmpty else { return }
        var layer = context
        layer.opacity = 0.86 * light
        layer.addFilter(.blur(radius: 1.1 * room.scale))
        layer.drawLayer { layer in
            for part in ink.soft + ink.fine { draw(part, Color(hex: 0x2A1B42), layer) }
            layer.blendMode = .destinationOut
            for (hole, opacity) in ink.holes { draw(hole, .black.opacity(opacity), layer) }
        }
    }

    private func draw(_ part: Ink.Part, _ color: Color, _ context: GraphicsContext) {
        switch part {
        case .fill(let path): context.fill(path, with: .color(color))
        case let .line(path, width):
            guard width > 0.05 else { return }
            context.stroke(path, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round))
        }
    }
}

/// It opens softly, and is gone.
private func ring(_ hint: (place: CGPoint, part: Double, size: Double), _ context: GraphicsContext) {
    for late in [0.0, 0.28] {
        let part = hint.part - late
        guard part > 0, part < 0.72 else { continue }
        let reach = (26 + 34 * part) * hint.size, fade = ease(part, 0, 0.15) * (1 - ease(part, 0.2, 0.72))
        let circle = Path(ellipseIn: CGRect(x: hint.place.x - reach, y: hint.place.y - reach, width: 2 * reach, height: 2 * reach))
        context.stroke(circle, with: .color(Color(hex: 0xFFF3D0).opacity(0.75 * fade)), lineWidth: 3)
    }
}

// MARK: - The floor

private struct Floor: View {
    let theatre: Theatre
    let room: Room

    var body: some View {
        let scene = theatre.scene, teddy = scene.pieces[Prop.teddy.rawValue].figure
        Canvas { context, _ in
            context.scaleBy(x: room.scale, y: room.scale)
            context.translateBy(x: 0, y: -room.top)
            let bear = context.resolveSymbol(id: "teddy")
            let pieces = scene.pieces.sorted { $0.place.y < $1.place.y }, lamp = 588.0
            for piece in pieces where piece.place.y < lamp { thing(piece, scene, bear, context) }
            context.lamp(room.owl, scene.eyes, scene.time)
            for piece in pieces where piece.place.y >= lamp { thing(piece, scene, bear, context) }
            motes(scene.time, context)
            if let hint = scene.hint, hint.place.y > Room.wall { ring(hint, context) }
        } symbols: {
            WhyToyTeddy(hang: teddy.hang, legs: teddy.legs, ears: teddy.legs * 0.3, size: 0.74).tag("teddy")
        }
    }

    private func thing(_ piece: Piece, _ scene: Theatre.Scene, _ bear: GraphicsContext.ResolvedSymbol?, _ context: GraphicsContext) {
        // Its dark on the floor, away from the light.
        let high = min(1, piece.lift / 90), wide = Room.half(piece.prop) * 2 * (1 - 0.35 * high)
        let away = piece.light * 9
        var ground = context
        ground.addFilter(.blur(radius: (2.5 + 3 * high) * room.scale))
        ground.fill(
            Path(ellipseIn: CGRect(x: piece.place.x - wide / 2 - away, y: piece.place.y - 7, width: wide + away * 0.6, height: 13)),
            with: .color(Color(hex: 0x1A1026).opacity(0.5 * (1 - 0.6 * high)))
        )
        var context = context
        let held = -64 * piece.figure.hang
        context.translateBy(x: piece.place.x, y: piece.place.y - piece.lift + held)
        context.rotate(by: .degrees(piece.turn))
        context.scaleBy(x: 1 - piece.give * 0.8, y: 1 + piece.give)
        context.translateBy(x: 0, y: -held)
        if piece.prop == .teddy {
            if let bear { context.draw(bear, at: .zero, anchor: .center) }
        } else {
            context.toy(piece.prop, turning: piece.figure.life * piece.light * scene.time * 2)
        }
    }

    /// Dust in the light, so slow that it is hardly there.
    private func motes(_ time: Double, _ context: GraphicsContext) {
        for index in 0..<14 {
            let part = (time * (0.018 + 0.014 * scatter(index)) + scatter(index, 1)).truncatingRemainder(dividingBy: 1)
            let x = mix(room.owl.x - 30, room.bed + 10, part), y = 520 - 190 * part * scatter(index, 2) + 9 * sin(time * 0.5 + Double(index))
            let size = 1.4 + 1.6 * scatter(index, 3)
            context.fill(
                Path(ellipseIn: CGRect(x: x, y: y, width: size, height: size)),
                with: .color(Color(hex: 0xFFE9B8).opacity(0.5 * sin(part * .pi)))
            )
        }
    }
}
#endif

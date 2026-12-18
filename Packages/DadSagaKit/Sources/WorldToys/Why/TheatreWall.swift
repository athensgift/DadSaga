import DesignSystem
import SwiftUI

/// The shadows on the wall, and what flies there.
struct TheatreWall: View {
    let theatre: Theatre
    let room: Room

    var body: some View {
        let scene = theatre.scene
        RoomCanvas(room: room) { context in
            let wall = CGRect(x: -10, y: room.top - 10, width: room.width + 20, height: Room.wall - room.top + 10)
            context.clip(to: Path(wall))
            // Who rides is one shadow with its host.
            var inks: [Int: Ink] = [:], order: [Int] = []
            for prop in Prop.carriersFirst {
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
                let bend = -cos(bird.bend * 2 * .pi) * (1 - bird.perched)
                air.at(bird.place, turn: bird.turn, across: bird.size, down: bird.size) {
                    $0.bird(flap: bird.flap, bend: bend, perched: bird.perched, time: scene.airTime)
                }
            }
            paint(air, 1, context)
            if let hint = scene.hint, hint.place.y < Room.wall { context.ring(hint) }
        }
    }

    private func add(_ mark: Mark, _ ink: inout Ink) {
        let size = mark.size * min(1, mark.age * 7) * min(1, (1 - mark.part) * 3.5)
        switch mark.kind {
        case .leaf:
            ink.at(mark.place, turn: 50 * sin(mark.age * 3.4 + mark.speed.dx) + mark.speed.dx * 6, across: size, down: size) {
                let leaf = [CGPoint(x: -7, y: 0), CGPoint(x: 1, y: -4.6), CGPoint(x: 10, y: 0), CGPoint(x: 1, y: 4.6)]
                $0.add(Form.round(leaf), fine: true)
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
            for part in ink.soft + ink.fine { draw(part, Color(rgb: 0x2A1B42), layer) }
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

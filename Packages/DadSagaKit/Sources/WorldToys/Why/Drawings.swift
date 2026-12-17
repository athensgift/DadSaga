import SwiftUI

/// What stands still: the wall with the light on it, the floor and the rug.
struct RoomBackdrop: View, Equatable {
    let room: Room

    var body: some View {
        RoomCanvas(room: room) { context in
            let width = room.width, top = room.top - 10, wall = Path(CGRect(x: -10, y: top, width: width + 20, height: Room.wall - top))
            context.fill(wall, with: .linearGradient(
                Gradient(colors: [Color(hex: 0x2C2C5E), Color(hex: 0x4A3F74)]), startPoint: CGPoint(x: 0, y: top), endPoint: CGPoint(x: 0, y: Room.wall)
            ))
            // Little moons and stars on its paper, hardly seen.
            for row in 0..<Int((Room.wall - top) / 46 + 1) {
                for column in 0..<Int(width / 58 + 2) {
                    let spot = CGPoint(x: Double(column) * 58 + (row % 2 == 0 ? 0 : 29) - 4, y: Room.wall - 34 - Double(row) * 46)
                    context.fill(star(spot, (row + column) % 3 == 0 ? 4.6 : 2.8), with: .color(Color(hex: 0xFFD9A0).opacity(0.16)))
                }
            }
            light(context)
            skirting(context)
            ground(context)
        }
        .background(Color(hex: 0x2C2C5E))
    }

    private func star(_ spot: CGPoint, _ size: Double) -> Path {
        Path { path in
            for index in 0..<10 {
                let angle = Double(index) / 10 * 2 * .pi - .pi / 2, reach = index % 2 == 0 ? size : size * 0.45
                let point = CGPoint(x: spot.x + cos(angle) * reach, y: spot.y + sin(angle) * reach)
                if index == 0 { path.move(to: point) } else { path.addLine(to: point) }
            }
            path.closeSubpath()
        }
    }

    /// A large warm pool, wider than it is high on a wide screen.
    private func light(_ context: GraphicsContext) {
        var context = context
        context.clip(to: Path(CGRect(x: -10, y: room.top - 10, width: room.width + 20, height: Room.wall - room.top + 10)))
        let reach = 330.0, wide = max(1, room.width / Room.narrowest * 0.94)
        context.translateBy(x: room.pool.x, y: room.pool.y)
        context.scaleBy(x: wide, y: 1 - room.top / Room.height * 0.7)
        let warm = Gradient(stops: [
            .init(color: Color(hex: 0xFFD694).opacity(0.97), location: 0), .init(color: Color(hex: 0xFBC27C).opacity(0.95), location: 0.35),
            .init(color: Color(hex: 0xEE9F68).opacity(0.82), location: 0.6), .init(color: Color(hex: 0xC9705F).opacity(0.42), location: 0.8),
            .init(color: Color(hex: 0x8A5078).opacity(0), location: 1)
        ])
        context.fill(
            Path(ellipseIn: CGRect(x: -reach, y: -reach, width: 2 * reach, height: 2 * reach)),
            with: .radialGradient(warm, center: .zero, startRadius: 0, endRadius: reach)
        )
        for index in 0..<26 {
            let spot = CGPoint(x: (scatter(index, 4) - 0.5) * 420, y: (scatter(index, 5) - 0.5) * 360)
            context.fill(star(spot, 3 + 2 * scatter(index, 6)), with: .color(Color(hex: 0xFFF0C9).opacity(0.28)))
        }
    }

    private func skirting(_ context: GraphicsContext) {
        let box = CGRect(x: -10, y: Room.wall, width: room.width + 20, height: 15)
        context.fill(Path(box), with: .linearGradient(
            Gradient(colors: [Color(hex: 0x6D4A66), Color(hex: 0xB97F6C), Color(hex: 0xB97F6C), Color(hex: 0x75506A)]),
            startPoint: CGPoint(x: 0, y: 0), endPoint: CGPoint(x: room.width, y: 0)
        ))
        context.fill(Path(CGRect(x: -10, y: Room.wall, width: room.width + 20, height: 2.5)), with: .color(Color(hex: 0xFFD9A8).opacity(0.4)))
    }

    private func ground(_ context: GraphicsContext) {
        let top = Room.wall + 15, width = room.width
        context.fill(Path(CGRect(x: -10, y: top, width: width + 20, height: Room.height - top + 10)), with: .linearGradient(
            Gradient(colors: [Color(hex: 0x6E4650), Color(hex: 0x3A2740)]), startPoint: CGPoint(x: 0, y: top), endPoint: CGPoint(x: 0, y: Room.height)
        ))
        for index in -9...9 {
            let from = CGPoint(x: width / 2 + Double(index) * 62, y: top), to = CGPoint(x: width / 2 + Double(index) * 104, y: Room.height)
            context.stroke(Path { $0.addLines([from, to]) }, with: .color(Color(hex: 0x2D1C33).opacity(0.28)), lineWidth: 1.5)
        }
        // The light on the floor, from the owl to the wall.
        var glow = context
        glow.translateBy(x: room.owl.x - 60, y: 520)
        glow.scaleBy(x: 1, y: 0.42)
        let reach = max(300, width * 0.62)
        glow.fill(Path(ellipseIn: CGRect(x: -reach, y: -reach, width: 2 * reach, height: 2 * reach)), with: .radialGradient(
            Gradient(stops: [
                .init(color: Color(hex: 0xFFC477).opacity(0.72), location: 0), .init(color: Color(hex: 0xF0975E).opacity(0.34), location: 0.5),
                .init(color: Color(hex: 0xF0975E).opacity(0), location: 1)
            ]), center: .zero, startRadius: 0, endRadius: reach
        ))
        // The rug with the toys, out of the light.
        let rug = CGRect(x: 12, y: 618, width: width - 24, height: 54)
        context.fill(Path(roundedRect: rug, cornerRadius: 27), with: .color(Color(hex: 0x4E3F74)))
        context.stroke(
            Path(roundedRect: rug.insetBy(dx: 6, dy: 6), cornerRadius: 21), with: .color(Color(hex: 0x8E79B4).opacity(0.65)),
            style: StrokeStyle(lineWidth: 2.5, lineCap: .round, dash: [7, 8])
        )
    }
}

/// Over the child's legs.
struct Bed: View, Equatable {
    let room: Room

    var body: some View {
        RoomCanvas(room: room) { context in
            let end = room.bed, seat = room.seat
            // The foot of the bed, low, and its side.
            context.box(CGRect(x: end - 14, y: 478, width: 17, height: 122), 8, Color(hex: 0xA9705A))
            context.box(CGRect(x: -20, y: 560, width: end + 12, height: 28), 6, Color(hex: 0x97614F))
            context.box(CGRect(x: -20, y: 560, width: end + 12, height: 5), 2, Color(hex: 0xC08A6E))
            let blanket = Path { path in
                path.move(to: CGPoint(x: -20, y: 508))
                path.addCurve(to: CGPoint(x: seat.x + 34, y: 499), control1: CGPoint(x: seat.x - 50, y: 494), control2: CGPoint(x: seat.x, y: 499))
                // Its knees.
                path.addCurve(to: CGPoint(x: end - 8, y: 506), control1: CGPoint(x: seat.x + 52, y: 484), control2: CGPoint(x: end - 26, y: 490))
                path.addQuadCurve(to: CGPoint(x: end - 8, y: 572), control: CGPoint(x: end - 2, y: 540))
                path.addQuadCurve(to: CGPoint(x: -20, y: 570), control: CGPoint(x: end / 2, y: 580))
                path.closeSubpath()
            }
            context.fill(blanket, with: .linearGradient(
                Gradient(colors: [Color(hex: 0x3E5D86), Color(hex: 0x5E88A6), Color(hex: 0x7FA7B4)]), startPoint: CGPoint(x: 0, y: 560), endPoint: CGPoint(x: end, y: 500)
            ))
            var pattern = context
            pattern.clip(to: blanket)
            for index in 0..<Int(end / 24 + 2) * 3 {
                let row = index % 3, x = Double(index / 3) * 27 + (row % 2 == 0 ? 2 : 15)
                pattern.fill(Path(ellipseIn: CGRect(x: x, y: 520 + Double(row) * 18, width: 5, height: 5)), with: .color(.white.opacity(0.28)))
            }
            let fold = Path { path in
                path.move(to: CGPoint(x: -20, y: 510))
                path.addCurve(to: CGPoint(x: seat.x + 34, y: 501), control1: CGPoint(x: seat.x - 50, y: 496), control2: CGPoint(x: seat.x, y: 501))
            }
            context.stroke(fold, with: .color(Color(hex: 0xD9DEEA)), style: StrokeStyle(lineWidth: 11, lineCap: .round))
        }
    }
}

extension GraphicsContext {
    func box(_ frame: CGRect, _ radius: Double, _ color: Color) { fill(Path(roundedRect: frame, cornerRadius: radius), with: .color(color)) }

    func oval(_ x: Double, _ y: Double, _ width: Double, _ height: Double, _ color: Color) {
        fill(Path(ellipseIn: CGRect(x: x - width / 2, y: y - height / 2, width: width, height: height)), with: .color(color))
    }

    private func line(_ points: [CGPoint], _ width: Double, _ color: Color) {
        stroke(Path { $0.addLines(points) }, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round))
    }

    private func polygon(_ points: [CGPoint], _ color: Color) {
        let path = Path {
            $0.addLines(points)
            $0.closeSubpath()
        }
        fill(path, with: .color(color))
        stroke(path, with: .color(color), style: StrokeStyle(lineWidth: 3, lineJoin: .round))
    }

    // MARK: The toys, each with its light side to the right

    func toy(_ prop: Prop, turning: Double) {
        switch prop {
        case .bucket: bucket()
        case .stick: stick()
        case .box: musicBox(turning)
        case .ball: ball()
        case .teddy: break
        }
    }

    private func bucket() {
        let arch = Path { $0.addArc(center: CGPoint(x: 0, y: -42), radius: 24, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false) }
        stroke(arch.applying(CGAffineTransform(translationX: 0, y: 42).concatenating(CGAffineTransform(scaleX: 1, y: 1.28)).concatenating(CGAffineTransform(translationX: 0, y: -42))),
               with: .color(Color(hex: 0xF2EEE4)), style: StrokeStyle(lineWidth: 3.6, lineCap: .round))
        polygon([CGPoint(x: -25, y: -40), CGPoint(x: 25, y: -40), CGPoint(x: 17, y: -1.5), CGPoint(x: -17, y: -1.5)], Color(hex: 0xE9A92C))
        polygon([CGPoint(x: -8, y: -40), CGPoint(x: 25, y: -40), CGPoint(x: 17, y: -1.5), CGPoint(x: -5, y: -1.5)], Color(hex: 0xFAC742))
        line([CGPoint(x: 18, y: -33), CGPoint(x: 13, y: -8)], 3, Color(hex: 0xFFE69A))
        box(CGRect(x: -29, y: -46, width: 58, height: 8), 4, Color(hex: 0xFFDB70))
    }

    private func stick() {
        box(CGRect(x: -29, y: -12, width: 58, height: 13), 6.5, Color(hex: 0x74482C))
        box(CGRect(x: -28, y: -12, width: 56, height: 10), 5, Color(hex: 0xB27B4B))
        line([CGPoint(x: -15, y: -8), CGPoint(x: -4, y: -7.5)], 1.5, Color(hex: 0x74482C))
        line([CGPoint(x: 5, y: -5.5), CGPoint(x: 16, y: -6)], 1.5, Color(hex: 0x74482C))
        oval(25, -7, 5, 8, Color(hex: 0xE3B27C))
    }

    private func musicBox(_ turning: Double) {
        let axle = CGPoint(x: -33, y: -19), knob = CGPoint(x: axle.x - 12 * cos(turning), y: axle.y - 12 * sin(turning))
        line([CGPoint(x: -23, y: axle.y), axle, knob], 4, Color(hex: 0xC9C3BC))
        box(CGRect(x: -25, y: -35, width: 51, height: 35), 6, Color(hex: 0x9E4650))
        box(CGRect(x: -6, y: -35, width: 32, height: 35), 6, Color(hex: 0xBD5859))
        box(CGRect(x: -27, y: -39, width: 55, height: 9), 4.5, Color(hex: 0xDB7C6E))
        oval(1, -15, 20, 20, Color(hex: 0xF2CC8C))
        // A note, drawn and not written.
        oval(-1.5, -11, 6, 4.5, Color(hex: 0x3A2536))
        line([CGPoint(x: 1, y: -11.5), CGPoint(x: 1, y: -21), CGPoint(x: 5, y: -18)], 1.6, Color(hex: 0x3A2536))
        oval(knob.x, knob.y, 13, 13, Color(hex: 0xE0A633))
        oval(knob.x + 1.5, knob.y - 1.5, 8, 8, Color(hex: 0xFFDB70))
    }

    private func ball() {
        let whole = Path(ellipseIn: CGRect(x: -22, y: -44, width: 44, height: 44))
        fill(whole, with: .color(Color(hex: 0xD9574F)))
        var inside = self
        inside.clip(to: whole)
        inside.fill(Path(ellipseIn: CGRect(x: -12, y: -50, width: 24, height: 56)), with: .color(Color(hex: 0xF6E7CE)))
        inside.fill(Path(ellipseIn: CGRect(x: 14, y: -50, width: 30, height: 56)), with: .color(Color(hex: 0x4D90A8)))
        inside.fill(Path(ellipseIn: CGRect(x: -44, y: -50, width: 30, height: 56)), with: .color(Color(hex: 0x3E7690)))
        oval(0, -42, 9, 5, Color(hex: 0xFFDB70))
        oval(10, -33, 8, 6, .white.opacity(0.5))
    }

    // MARK: The light: a toy owl that glows, with no bulb, flame, plug or cord, alone on its table

    func lamp(_ spot: CGPoint, _ eyes: [Double], _ time: Double) {
        for side in [-1.0, 1] {
            line([CGPoint(x: spot.x + side * 20, y: 548), CGPoint(x: spot.x + side * 26, y: 598)], 6, Color(hex: 0x6E4434))
        }
        oval(spot.x, 549, 78, 18, Color(hex: 0x84523A))
        oval(spot.x, 545, 78, 17, Color(hex: 0xC98A58))
        // It breathes, very slowly.
        let reach = 116 + 3 * sin(time * 0.9)
        fill(Path(ellipseIn: CGRect(x: spot.x - reach, y: spot.y - reach, width: 2 * reach, height: 2 * reach)), with: .radialGradient(
            Gradient(stops: [
                .init(color: Color(hex: 0xFFE3A0).opacity(0.62), location: 0), .init(color: Color(hex: 0xFFC060).opacity(0.24), location: 0.42),
                .init(color: Color(hex: 0xFFB050).opacity(0), location: 1)
            ]), center: spot, startRadius: 0, endRadius: reach
        ))
        for side in [-1.0, 1] {
            polygon([spot.moved(side * 22, -16), spot.moved(side * 22, -42), spot.moved(side * 6, -32)], Color(hex: 0xFFC46A))
            oval(spot.x + side * 10, 541, 15, 8, Color(hex: 0xD97833))
        }
        let body = CGRect(x: spot.x - 28, y: spot.y - 37, width: 56, height: 70)
        fill(Path(roundedRect: body, cornerRadius: 27), with: .radialGradient(
            Gradient(colors: [Color(hex: 0xFFF6D2), Color(hex: 0xFFC668)]), center: spot.moved(0, 4), startRadius: 4, endRadius: 48
        ))
        for side in [-1.0, 1] {
            oval(spot.x + side * 22, spot.y + 9, 12, 33, Color(hex: 0xEDA352).opacity(0.55))
            for row in 0..<2 { oval(spot.x + side * 6, spot.y + 14 + Double(row) * 8, 8, 5, Color(hex: 0xF3B45C).opacity(0.6)) }
        }
        for (side, open) in zip([-1.0, 1], eyes) { eye(spot.moved(side * 11.5, -11), open) }
        polygon([spot.moved(-3.5, 0), spot.moved(3.5, 0), spot.moved(0, 6)], Color(hex: 0xD97833))
    }

    private func eye(_ spot: CGPoint, _ open: Double) {
        oval(spot.x, spot.y, 21, 21, .white)
        // It looks at the wall and the child.
        oval(spot.x - 2.5, spot.y - 1, 10.5, 10.5, Color(hex: 0x2A1B2E))
        oval(spot.x - 0.5, spot.y - 3, 3.4, 3.4, .white)
        guard open < 0.99 else { return }
        var lid = self
        lid.clip(to: Path(ellipseIn: CGRect(x: spot.x - 11, y: spot.y - 11, width: 22, height: 22)))
        lid.fill(Path(CGRect(x: spot.x - 11, y: spot.y - 11, width: 22, height: 22 * (1 - open))), with: .color(Color(hex: 0xEDA352)))
    }
}

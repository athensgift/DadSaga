import DesignSystem
import SwiftUI

/// What stands still: the wall with the light on it, the floor and the rug.
struct RoomBackdrop: View, Equatable {
    let room: Room

    var body: some View {
        RoomCanvas(room: room) { context in
            paper(context)
            light(context)
            skirting(context)
            ground(context)
        }
        .background(Color(rgb: 0x2C2C5E))
    }

    private func paper(_ context: GraphicsContext) {
        let width = room.width, top = room.top - 10
        context.fill(Path(CGRect(x: -10, y: top, width: width + 20, height: Room.wall - top)), with: .linearGradient(
            Gradient(colors: [Color(rgb: 0x2C2C5E), Color(rgb: 0x4A3F74)]), startPoint: CGPoint(x: 0, y: top),
            endPoint: CGPoint(x: 0, y: Room.wall)
        ))
        // Little moons and stars on its paper, hardly seen.
        for row in 0..<Int((Room.wall - top) / 46 + 1) {
            for column in 0..<Int(width / 58 + 2) {
                let across = Double(column) * 58 + (row % 2 == 0 ? 0 : 29) - 4
                let spot = CGPoint(x: across, y: Room.wall - 34 - Double(row) * 46)
                context.fill(star(spot, (row + column) % 3 == 0 ? 4.6 : 2.8), with: .color(Color(rgb: 0xFFD9A0).opacity(0.16)))
            }
        }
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
            .init(color: Color(rgb: 0xFFD694).opacity(0.97), location: 0),
            .init(color: Color(rgb: 0xFBC27C).opacity(0.95), location: 0.35),
            .init(color: Color(rgb: 0xEE9F68).opacity(0.82), location: 0.6),
            .init(color: Color(rgb: 0xC9705F).opacity(0.42), location: 0.8),
            .init(color: Color(rgb: 0x8A5078).opacity(0), location: 1)
        ])
        context.fill(
            Path(ellipseIn: CGRect(x: -reach, y: -reach, width: 2 * reach, height: 2 * reach)),
            with: .radialGradient(warm, center: .zero, startRadius: 0, endRadius: reach)
        )
        for index in 0..<26 {
            let spot = CGPoint(x: (scatter(index, 4) - 0.5) * 420, y: (scatter(index, 5) - 0.5) * 360)
            context.fill(star(spot, 3 + 2 * scatter(index, 6)), with: .color(Color(rgb: 0xFFF0C9).opacity(0.28)))
        }
    }

    private func skirting(_ context: GraphicsContext) {
        let box = CGRect(x: -10, y: Room.wall, width: room.width + 20, height: 15)
        context.fill(Path(box), with: .linearGradient(
            Gradient(colors: [Color(rgb: 0x6D4A66), Color(rgb: 0xB97F6C), Color(rgb: 0xB97F6C), Color(rgb: 0x75506A)]),
            startPoint: CGPoint(x: 0, y: 0), endPoint: CGPoint(x: room.width, y: 0)
        ))
        let edge = CGRect(x: -10, y: Room.wall, width: room.width + 20, height: 2.5)
        context.fill(Path(edge), with: .color(Color(rgb: 0xFFD9A8).opacity(0.4)))
    }

    private func ground(_ context: GraphicsContext) {
        let top = Room.wall + 15, width = room.width
        context.fill(Path(CGRect(x: -10, y: top, width: width + 20, height: Room.height - top + 10)), with: .linearGradient(
            Gradient(colors: [Color(rgb: 0x6E4650), Color(rgb: 0x3A2740)]), startPoint: CGPoint(x: 0, y: top),
            endPoint: CGPoint(x: 0, y: Room.height)
        ))
        for index in -9...9 {
            let far = CGPoint(x: width / 2 + Double(index) * 62, y: top)
            let near = CGPoint(x: width / 2 + Double(index) * 104, y: Room.height)
            context.stroke(Path { $0.addLines([far, near]) }, with: .color(Color(rgb: 0x2D1C33).opacity(0.28)), lineWidth: 1.5)
        }
        // The light on the floor, from the owl to the wall.
        var glow = context
        glow.translateBy(x: room.owl.x - 60, y: 520)
        glow.scaleBy(x: 1, y: 0.42)
        let reach = max(300, width * 0.62)
        glow.fill(Path(ellipseIn: CGRect(x: -reach, y: -reach, width: 2 * reach, height: 2 * reach)), with: .radialGradient(
            Gradient(stops: [
                .init(color: Color(rgb: 0xFFC477).opacity(0.72), location: 0),
                .init(color: Color(rgb: 0xF0975E).opacity(0.34), location: 0.5),
                .init(color: Color(rgb: 0xF0975E).opacity(0), location: 1)
            ]), center: .zero, startRadius: 0, endRadius: reach
        ))
        // The rug with the toys, out of the light.
        let rug = CGRect(x: 12, y: 618, width: width - 24, height: 54)
        context.fill(Path(roundedRect: rug, cornerRadius: 27), with: .color(Color(rgb: 0x4E3F74)))
        context.stroke(
            Path(roundedRect: rug.insetBy(dx: 6, dy: 6), cornerRadius: 21), with: .color(Color(rgb: 0x8E79B4).opacity(0.65)),
            style: StrokeStyle(lineWidth: 2.5, lineCap: .round, dash: [7, 8])
        )
    }
}

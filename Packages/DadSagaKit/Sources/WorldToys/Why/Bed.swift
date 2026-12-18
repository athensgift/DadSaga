import DesignSystem
import SwiftUI

/// Over the child's legs.
struct Bed: View, Equatable {
    let room: Room

    var body: some View {
        RoomCanvas(room: room) { context in
            let end = room.bed, seat = room.seat
            // The foot of the bed, low, and its side.
            context.box(CGRect(x: end - 14, y: 478, width: 17, height: 122), 8, Color(rgb: 0xA9705A))
            context.box(CGRect(x: -20, y: 560, width: end + 12, height: 28), 6, Color(rgb: 0x97614F))
            context.box(CGRect(x: -20, y: 560, width: end + 12, height: 5), 2, Color(rgb: 0xC08A6E))
            let blanket = Path { path in
                path.move(to: CGPoint(x: -20, y: 508))
                path.addCurve(
                    to: CGPoint(x: seat.x + 34, y: 499), control1: CGPoint(x: seat.x - 50, y: 494),
                    control2: CGPoint(x: seat.x, y: 499)
                )
                // Its knees.
                path.addCurve(
                    to: CGPoint(x: end - 8, y: 506), control1: CGPoint(x: seat.x + 52, y: 484),
                    control2: CGPoint(x: end - 26, y: 490)
                )
                path.addQuadCurve(to: CGPoint(x: end - 8, y: 572), control: CGPoint(x: end - 2, y: 540))
                path.addQuadCurve(to: CGPoint(x: -20, y: 570), control: CGPoint(x: end / 2, y: 580))
                path.closeSubpath()
            }
            context.fill(blanket, with: .linearGradient(
                Gradient(colors: [Color(rgb: 0x3E5D86), Color(rgb: 0x5E88A6), Color(rgb: 0x7FA7B4)]),
                startPoint: CGPoint(x: 0, y: 560), endPoint: CGPoint(x: end, y: 500)
            ))
            var pattern = context
            pattern.clip(to: blanket)
            for index in 0..<Int(end / 24 + 2) * 3 {
                let row = index % 3, x = Double(index / 3) * 27 + (row % 2 == 0 ? 2 : 15)
                let dot = CGRect(x: x, y: 520 + Double(row) * 18, width: 5, height: 5)
                pattern.fill(Path(ellipseIn: dot), with: .color(.white.opacity(0.28)))
            }
            let fold = Path { path in
                path.move(to: CGPoint(x: -20, y: 510))
                path.addCurve(
                    to: CGPoint(x: seat.x + 34, y: 501), control1: CGPoint(x: seat.x - 50, y: 496),
                    control2: CGPoint(x: seat.x, y: 501)
                )
            }
            context.stroke(fold, with: .color(Color(rgb: 0xD9DEEA)), style: StrokeStyle(lineWidth: 11, lineCap: .round))
        }
    }
}

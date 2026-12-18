import DesignSystem
import SwiftUI

extension GraphicsContext {
    /// The light: a toy owl that glows, with no bulb, flame, plug or cord, alone on its table.
    func lamp(_ spot: CGPoint, _ eyes: [Double], _ time: Double) {
        for side in [-1.0, 1] {
            line([CGPoint(x: spot.x + side * 20, y: 548), CGPoint(x: spot.x + side * 26, y: 598)], 6, Color(rgb: 0x6E4434))
        }
        oval(spot.x, 549, 78, 18, Color(rgb: 0x84523A))
        oval(spot.x, 545, 78, 17, Color(rgb: 0xC98A58))
        // It breathes, very slowly.
        let reach = 116 + 3 * sin(time * 0.9)
        let glow = CGRect(x: spot.x - reach, y: spot.y - reach, width: 2 * reach, height: 2 * reach)
        fill(Path(ellipseIn: glow), with: .radialGradient(
            Gradient(stops: [
                .init(color: Color(rgb: 0xFFE3A0).opacity(0.62), location: 0),
                .init(color: Color(rgb: 0xFFC060).opacity(0.24), location: 0.42),
                .init(color: Color(rgb: 0xFFB050).opacity(0), location: 1)
            ]), center: spot, startRadius: 0, endRadius: reach
        ))
        for side in [-1.0, 1] {
            polygon([spot.moved(side * 22, -16), spot.moved(side * 22, -42), spot.moved(side * 6, -32)], Color(rgb: 0xFFC46A))
            oval(spot.x + side * 10, 541, 15, 8, Color(rgb: 0xD97833))
        }
        let body = CGRect(x: spot.x - 28, y: spot.y - 37, width: 56, height: 70)
        fill(Path(roundedRect: body, cornerRadius: 27), with: .radialGradient(
            Gradient(colors: [Color(rgb: 0xFFF6D2), Color(rgb: 0xFFC668)]), center: spot.moved(0, 4), startRadius: 4,
            endRadius: 48
        ))
        for side in [-1.0, 1] {
            oval(spot.x + side * 22, spot.y + 9, 12, 33, Color(rgb: 0xEDA352).opacity(0.55))
            for row in 0..<2 {
                oval(spot.x + side * 6, spot.y + 14 + Double(row) * 8, 8, 5, Color(rgb: 0xF3B45C).opacity(0.6))
            }
        }
        for (side, open) in zip([-1.0, 1], eyes) { eye(spot.moved(side * 11.5, -11), open) }
        polygon([spot.moved(-3.5, 0), spot.moved(3.5, 0), spot.moved(0, 6)], Color(rgb: 0xD97833))
    }

    private func eye(_ spot: CGPoint, _ open: Double) {
        oval(spot.x, spot.y, 21, 21, .white)
        // It looks at the wall and the child.
        oval(spot.x - 2.5, spot.y - 1, 10.5, 10.5, Color(rgb: 0x2A1B2E))
        oval(spot.x - 0.5, spot.y - 3, 3.4, 3.4, .white)
        guard open < 0.99 else { return }
        var lid = self
        lid.clip(to: Path(ellipseIn: CGRect(x: spot.x - 11, y: spot.y - 11, width: 22, height: 22)))
        let closed = CGRect(x: spot.x - 11, y: spot.y - 11, width: 22, height: 22 * (1 - open))
        lid.fill(Path(closed), with: .color(Color(rgb: 0xEDA352)))
    }
}

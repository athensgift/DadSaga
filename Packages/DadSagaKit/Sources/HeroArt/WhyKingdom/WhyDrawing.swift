import SwiftUI

/// The few shapes the room and its things are drawn from, in the room's units.
extension GraphicsContext {
    func oval(_ x: Double, _ y: Double, _ width: Double, _ height: Double, _ color: Color) {
        fill(Path(ellipseIn: CGRect(x: x - width / 2, y: y - height / 2, width: width, height: height)), with: .color(color))
    }

    func box(_ frame: CGRect, radius: Double, _ color: Color) {
        fill(Path(roundedRect: frame, cornerRadius: radius), with: .color(color))
    }

    func line(_ points: [CGPoint], width: Double, _ color: Color) {
        let path = Path { $0.addLines(points) }
        stroke(path, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round))
    }

    func polygon(_ points: [CGPoint], _ color: Color) {
        let path = Path { path in
            path.addLines(points)
            path.closeSubpath()
        }
        fill(path, with: .color(color))
        // Soft corners.
        stroke(path, with: .color(color), style: StrokeStyle(lineWidth: 2, lineJoin: .round))
    }

    func halo(_ center: CGPoint, radius: Double, _ color: Color, _ opacity: Double) {
        let box = CGRect(x: center.x - radius, y: center.y - radius, width: 2 * radius, height: 2 * radius)
        let stops: [Gradient.Stop] = [
            .init(color: color.opacity(opacity), location: 0), .init(color: color.opacity(opacity * 0.45), location: 0.35),
            .init(color: color.opacity(0), location: 1)
        ]
        fill(Path(ellipseIn: box), with: .radialGradient(
            Gradient(stops: stops), center: center, startRadius: 0, endRadius: radius
        ))
    }

    /// The same, moved, turned about `pivot` over the new zero, and drawn by `draw`.
    func placed(at foot: CGPoint, turn: Double = 0, pivot: Double = 0, _ draw: (inout GraphicsContext) -> Void) {
        var context = self
        context.translateBy(x: foot.x, y: foot.y + pivot)
        context.rotate(by: .degrees(turn))
        context.translateBy(x: 0, y: -pivot)
        draw(&context)
    }
}

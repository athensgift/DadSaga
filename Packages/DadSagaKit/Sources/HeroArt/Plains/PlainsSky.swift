import SwiftUI

/// The sky, the hills and the hedge, with the sun where it is.
struct PlainsSky: View, Equatable {
    let sun: Double

    static func sun(_ high: Double, in size: CGSize) -> CGPoint {
        let top = PlainsGrass.top(in: size)
        return CGPoint(x: size.width * (0.66 + 0.12 * high), y: top * (0.62 - 0.38 * high))
    }

    var body: some View {
        Canvas { context, whole in
            let unit = PlainsMeadow.unit(in: whole), size = CGSize(width: whole.width / unit, height: whole.height / unit)
            context.scaleBy(x: unit, y: unit)
            draw(in: context, size)
        }
    }

    /// Between the colours of the low sun and of the high one.
    private func blend(_ low: SIMD3<Double>, _ high: SIMD3<Double>) -> Color {
        let color = low + (high - low) * sun
        return Color(red: color.x, green: color.y, blue: color.z)
    }

    private func draw(in context: GraphicsContext, _ size: CGSize) {
        let top = PlainsGrass.top(in: size)
        drawAir(in: context, size, top)
        drawHills(in: context, size, first: CGRect(x: 30, y: top - 46, width: 250, height: 90),
                  blend(SIMD3(0.74, 0.82, 0.74), SIMD3(0.72, 0.85, 0.76)))
        drawHills(in: context, size, first: CGRect(x: -60, y: top - 33, width: 190, height: 90),
                  blend(SIMD3(0.62, 0.76, 0.62), SIMD3(0.60, 0.79, 0.62)))
        drawHedge(in: context, size, top)
        // The ground under the blades, and the lawn itself until they are there (ADR-0146 §5).
        let ground = CGRect(x: 0, y: top - 8, width: size.width, height: size.height)
        context.fill(Path(ground), with: .linearGradient(
            Gradient(colors: [
                Color(red: 0.62, green: 0.76, blue: 0.56), Color(red: 0.28, green: 0.52, blue: 0.32),
                Color(red: 0.12, green: 0.36, blue: 0.2)
            ]), startPoint: CGPoint(x: 0, y: top - 8), endPoint: CGPoint(x: 0, y: size.height)
        ))
        // The last of the night's mist, along the hedge.
        context.fill(Path(CGRect(x: 0, y: top - 42, width: size.width, height: 60)), with: .linearGradient(
            Gradient(colors: [.white.opacity(0), .white.opacity(0.42 - 0.25 * sun), .white.opacity(0)]),
            startPoint: CGPoint(x: 0, y: top - 42), endPoint: CGPoint(x: 0, y: top + 18)
        ))
    }

    private func drawAir(in context: GraphicsContext, _ size: CGSize, _ top: Double) {
        let all = Path(CGRect(origin: .zero, size: size))
        context.fill(all, with: .linearGradient(
            Gradient(colors: [
                blend(SIMD3(0.62, 0.78, 0.90), SIMD3(0.49, 0.76, 0.94)), blend(SIMD3(1, 0.84, 0.66), SIMD3(0.93, 0.95, 0.88))
            ]), startPoint: .zero, endPoint: CGPoint(x: 0, y: top * 0.95)
        ))
        let place = Self.sun(sun, in: size)
        context.fill(all, with: .radialGradient(
            Gradient(colors: [
                Color(red: 1, green: 0.93, blue: 0.68).opacity(0.95), Color(red: 1, green: 0.88, blue: 0.6).opacity(0.35), .clear
            ]), center: place, startRadius: 12, endRadius: 170
        ))
        context.oval(place.x, place.y, 38, 38, Color(red: 1, green: 0.97, blue: 0.84))
        drawCloud(in: context, CGPoint(x: size.width * 0.36, y: top * 0.30), 70)
        drawCloud(in: context, CGPoint(x: size.width * 0.93, y: top * 0.22), 56)
        drawCloud(in: context, CGPoint(x: size.width * 0.12, y: top * 0.62), 48)
    }

    /// Three puffs, each in parts of its width.
    private func drawCloud(in context: GraphicsContext, _ place: CGPoint, _ wide: Double) {
        let color = Color.white.opacity(0.7)
        context.oval(place.x, place.y, wide, 0.2 * wide, color)
        context.oval(place.x - 0.16 * wide, place.y - 0.08 * wide, 0.42 * wide, 0.28 * wide, color)
        context.oval(place.x + 0.14 * wide, place.y - 0.11 * wide, 0.5 * wide, 0.34 * wide, color)
    }

    /// Its lighter clumps where the sun is.
    private func drawHedge(in context: GraphicsContext, _ size: CGSize, _ top: Double) {
        let colors = [
            Color(red: 0.36, green: 0.58, blue: 0.40), Color(red: 0.44, green: 0.67, blue: 0.44),
            Color(red: 0.54, green: 0.76, blue: 0.50)
        ]
        for (row, color) in colors.enumerated() {
            for index in -1...Int(size.width / 17) + 1 {
                let dice = Double((index * 7 + row * 5 + 22) % 11) / 11
                let radius = [16.0, 12, 8][row] + dice * 6, rise = [12.0, 5, 10][row] + dice * [9.0, 5, 11][row]
                context.oval(Double(index) * 17 + dice * 12, top - rise, radius * 2.1, radius * 1.8, color)
            }
        }
    }

    /// A row of them, all like the first.
    private func drawHills(in context: GraphicsContext, _ size: CGSize, first: CGRect, _ color: Color) {
        let wide = first.width
        var path = Path()
        for index in -1...Int(size.width / wide * 1.6) + 1 {
            path.addEllipse(in: first.offsetBy(dx: Double(index) * wide * 0.66 - wide / 2, dy: 0))
        }
        context.fill(path, with: .color(color))
    }
}

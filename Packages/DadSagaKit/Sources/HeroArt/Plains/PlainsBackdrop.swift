import SwiftUI

/// The Plains early in the morning, filling the screen behind `PlainsStage` (ADR-0136 §2): a low sun, the hedge along the
/// back, and the lawn. No water and no road. Nothing in it moves.
public struct PlainsBackdrop: View {
    private let stage: CGRect

    /// - Parameter stage: where `PlainsStage` stands on the screen; its lawn and this one meet.
    public init(stage: CGRect) {
        self.stage = stage
    }

    public var body: some View {
        Canvas { context, size in
            PlainsLandscape(size: size, stage: stage).draw(in: &context)
        }
        .environment(\.colorScheme, .light)
        .accessibilityHidden(true)
    }
}

private struct PlainsLandscape {
    let size: CGSize
    /// The canvas's own unit.
    let unit: CGFloat
    /// Where the canvas's left edge and top are on the screen.
    let origin: CGPoint

    init(size: CGSize, stage: CGRect) {
        self.size = size
        let hasStage = stage.width > 0 && stage.height > 0
        let place = hasStage ? stage : CGRect(x: 0, y: 0, width: size.width, height: size.height * 0.55)
        unit = max(0.1, GameStage.width(in: place.size) / GameStage.width)
        origin = CGPoint(
            x: place.midX - GameStage.width / 2 * unit, y: place.maxY - GameStage.designSize.height * unit
        )
    }

    private func y(_ canvas: Double) -> CGFloat { origin.y + canvas * unit }
    private var lawnTop: CGFloat { y(PlainsLawn.point(of: .init(x: 0, y: PlainsLawn.back)).y) }

    func draw(in context: inout GraphicsContext) {
        drawSky(in: &context)
        drawHills(in: &context)
        drawHedge(in: &context)
        drawLawn(in: &context)
    }

    private func drawSky(in context: inout GraphicsContext) {
        context.fill(Path(CGRect(x: 0, y: 0, width: size.width, height: max(0, lawnTop) + 1)), with: .linearGradient(
            Gradient(colors: [PlainsPalette.skyTop, PlainsPalette.skyLow]), startPoint: .zero,
            endPoint: CGPoint(x: 0, y: y(16))
        ))
        // Low, on the left: every shadow falls to the right.
        let sun = CGPoint(x: origin.x + 44 * unit, y: y(-34))
        context.fill(circle(sun, 150), with: .radialGradient(
            Gradient(stops: [(0, 0.95), (0.25, 0.5), (0.6, 0.14), (1, 0)].map { place, share in
                .init(color: PlainsPalette.sunlight.opacity(share), location: place)
            }), center: sun, startRadius: 10 * unit, endRadius: 150 * unit
        ))
        context.fill(circle(sun, 19), with: .color(PlainsPalette.sun))
        for (x, height, width) in [(250.0, -62.0, 84.0), (318, -34, 58), (120, -92, 66)] {
            let cloud = [(0.0, 0.0, 1.0, 0.2), (-0.16, -0.08, 0.42, 0.28), (0.14, -0.11, 0.5, 0.34)]
            for (across, rise, wide, high) in cloud {
                context.fill(Path(ellipseIn: CGRect(
                    x: origin.x + (x + (across - wide / 2) * width) * unit, y: y(height + (rise - high / 2) * width),
                    width: wide * width * unit, height: high * width * unit
                )), with: .color(PlainsPalette.cloud.opacity(0.75)))
            }
        }
    }

    private func circle(_ centre: CGPoint, _ radius: CGFloat) -> Path {
        Path(ellipseIn: CGRect(
            x: centre.x - radius * unit, y: centre.y - radius * unit, width: radius * 2 * unit, height: radius * 2 * unit
        ))
    }

    private func drawHills(in context: inout GraphicsContext) {
        for (top, high, wide, shift, color) in [
            (-4.0, 60.0, 310.0, 40.0, PlainsPalette.hillFar), (12, 50, 240, -70, PlainsPalette.hillNear)
        ] {
            var path = Path()
            for index in hills(wide: wide) {
                path.addEllipse(in: CGRect(
                    x: origin.x + (shift + Double(index) * wide * 0.7 - wide / 2) * unit, y: y(top),
                    width: wide * unit, height: high * 2 * unit
                ))
            }
            context.fill(path, with: .color(color))
        }
    }

    /// Enough of them to cover a screen wider than the canvas, on both sides of it.
    private func hills(wide: Double) -> ClosedRange<Int> {
        let step = wide * 0.7 * unit
        return -Int(origin.x / step) - 2 ... Int((size.width - origin.x) / step) + 2
    }

    /// Clumps in three greens, the lighter ones on top, where the sun is.
    private func drawHedge(in context: inout GraphicsContext) {
        context.fill(
            Path(CGRect(x: 0, y: y(38), width: size.width, height: max(0, lawnTop - y(38)) + 3 * unit)),
            with: .color(PlainsPalette.hedgeShade)
        )
        for (row, color) in [
            PlainsPalette.hedgeShade, PlainsPalette.hedge, PlainsPalette.hedgeLight, PlainsPalette.hedge
        ].enumerated() {
            var path = Path()
            for index in hills(wide: 30) {
                // A pattern that doesn't repeat where the eye can see it.
                let turn = Double((index * 7 + row * 5) % 11 + 11).truncatingRemainder(dividingBy: 11) / 11
                let radius = [17.0, 14, 8, 13][row] + turn * 6
                let height = [30.0, 46, 40, 76][row] + turn * [8.0, 12, 24, 10][row]
                path.addEllipse(in: CGRect(
                    x: origin.x + (Double(index) * 21 + turn * 12 - radius) * unit, y: y(height - radius),
                    width: radius * 2 * unit, height: radius * 1.8 * unit
                ))
            }
            context.fill(path, with: .color(color.opacity(row == 2 ? 0.55 : row == 3 ? 0.7 : 1)))
        }
    }

    private func drawLawn(in context: inout GraphicsContext) {
        let lawn = CGRect(x: 0, y: lawnTop, width: size.width, height: max(0, size.height - lawnTop))
        context.fill(Path(lawn), with: .linearGradient(
            Gradient(colors: [PlainsPalette.lawnFar, PlainsPalette.lawnNear]),
            startPoint: CGPoint(x: 0, y: lawnTop), endPoint: CGPoint(x: 0, y: y(GameStage.designSize.height))
        ))
        // The hedge's own shade at its foot.
        context.fill(Path(CGRect(x: 0, y: lawnTop, width: size.width, height: 9 * unit)), with: .linearGradient(
            Gradient(colors: [PlainsPalette.shade.opacity(0.3), PlainsPalette.shade.opacity(0)]),
            startPoint: CGPoint(x: 0, y: lawnTop), endPoint: CGPoint(x: 0, y: lawnTop + 9 * unit)
        ))
    }
}

import DesignSystem
import SwiftUI

/// The Land of No on a soft, grey noon, filling the screen behind `NoLandStage` (ADR-0136 §2): a low sky, two hills, the
/// yard, and rain that falls straight. No wind and no thunder (ADR-0143 §5).
public struct NoLandBackdrop: View {
    private let stage: CGRect
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    /// - Parameter stage: where `NoLandStage` stands on the screen; its ground and this one meet.
    public init(stage: CGRect) {
        self.stage = stage
    }

    public var body: some View {
        ZStack {
            Canvas { context, size in NoLandScape(size: size, stage: stage).draw(in: &context) }
            TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion || isStill)) { timeline in
                Canvas { context, size in
                    let time = reduceMotion || isStill ? 0 : timeline.date.timeIntervalSinceReferenceDate
                    NoLandScape(size: size, stage: stage).rain(in: &context, time: time)
                }
            }
        }
        .environment(\.colorScheme, .light)
        .accessibilityHidden(true)
    }
}

private struct NoLandScape {
    let size: CGSize
    let unit: CGFloat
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

    func draw(in context: inout GraphicsContext) {
        let ground = y(112)
        context.fill(Path(CGRect(x: 0, y: 0, width: size.width, height: max(0, ground) + 1)), with: .linearGradient(
            Gradient(colors: [NoLandPalette.skyTop, NoLandPalette.skyLow]), startPoint: .zero, endPoint: CGPoint(x: 0, y: ground)
        ))
        for (x, height, width) in [(70.0, -6.0, 150.0), (250, -34, 190), (380, 8, 140), (-60, -50, 170)] {
            for (across, rise, wide, high) in [(0.0, 0.0, 1.0, 0.2), (-0.16, -0.08, 0.42, 0.26), (0.14, -0.1, 0.5, 0.3)] {
                context.fill(Path(ellipseIn: CGRect(
                    x: origin.x + (x + (across - wide / 2) * width) * unit, y: y(height + (rise - high / 2) * width),
                    width: wide * width * unit, height: high * width * unit
                )), with: .color(NoLandPalette.cloud.opacity(0.8)))
            }
        }
        for (top, high, wide, shift, color) in [
            (66.0, 70.0, 330.0, 60.0, NoLandPalette.hillFar), (84, 50, 260, -50, NoLandPalette.hillNear)
        ] {
            let step = wide * 0.7 * unit
            var path = Path()
            for index in -Int(origin.x / step) - 2 ... Int((size.width - origin.x) / step) + 2 {
                path.addEllipse(in: CGRect(
                    x: origin.x + (shift + Double(index) * wide * 0.7 - wide / 2) * unit, y: y(top), width: wide * unit,
                    height: high * 2 * unit
                ))
            }
            context.fill(path, with: .color(color))
        }
        let yard = CGRect(x: 0, y: ground, width: size.width, height: max(0, size.height - ground))
        context.fill(Path(yard), with: .linearGradient(
            Gradient(colors: [NoLandPalette.grassFar, NoLandPalette.grassNear]), startPoint: CGPoint(x: 0, y: ground),
            endPoint: CGPoint(x: 0, y: y(290))
        ))
        drawTufts(in: &context)
    }

    private func drawTufts(in context: inout GraphicsContext) {
        let across = Int(size.width / (34 * unit)) + 2
        for row in 0..<7 {
            for index in 0..<across {
                let turn = Double((index * 7 + row * 5) % 11) / 11
                let foot = CGPoint(
                    x: (Double(index) + turn) * 34 * unit, y: y(126 + Double(row) * 27 + turn * 14)
                )
                var tuft = Path()
                for lean in [-3.0, 0, 3] {
                    tuft.move(to: foot)
                    tuft.addLine(to: CGPoint(x: foot.x + lean * unit, y: foot.y - (5 + turn * 3) * unit))
                }
                context.stroke(tuft, with: .color(NoLandPalette.tuft.opacity(0.45)), lineWidth: 1.2 * unit)
            }
        }
    }

    /// Straight down, thin and pale.
    func rain(in context: inout GraphicsContext, time: TimeInterval) {
        let count = min(160, Int(size.width * size.height / 5200))
        var drops = Path()
        for index in 0..<count {
            let x = Double((index * 613) % 997) / 997 * size.width, speed = 0.75 + Double((index * 31) % 17) / 40
            let fall = GameMotion.cycle(time * speed + Double((index * 389) % 991) / 991)
            let top = fall * (size.height + 40) - 30
            drops.move(to: CGPoint(x: x, y: top))
            drops.addLine(to: CGPoint(x: x, y: top + 15 * unit))
        }
        context.stroke(drops, with: .color(NoLandPalette.rain.opacity(0.6)), style: StrokeStyle(lineWidth: 1.3, lineCap: .round))
    }
}

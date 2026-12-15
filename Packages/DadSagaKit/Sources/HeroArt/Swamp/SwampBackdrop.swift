import SwiftUI

/// The Swamp at night, filling the screen behind `SwampStage` (ADR-0133 §4). It answers the crying, with no meter: as
/// the baby calms, the mist thins, the stars come out and the fireflies light up, one by one.
public struct SwampBackdrop: View, @MainActor Animatable {
    private var calm: Double
    private let horizon: CGFloat
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    /// - Parameters:
    ///   - calm: 0 while the baby cries hard, 1 asleep.
    ///   - horizon: where the water begins, from the top.
    public init(calm: Double, horizon: CGFloat) {
        self.calm = min(1, max(0, calm))
        self.horizon = horizon
    }

    public var animatableData: Double {
        get { calm }
        set { calm = newValue }
    }

    public var body: some View {
        let isResting = reduceMotion || isStill
        ZStack {
            LinearGradient(
                colors: [SwampPalette.skyTop, SwampPalette.skyMiddle, SwampPalette.skyLow], startPoint: .top, endPoint: .bottom
            )
            LinearGradient(
                colors: [SwampPalette.skyTopClear, SwampPalette.skyMiddleClear, SwampPalette.skyLowClear],
                startPoint: .top, endPoint: .bottom
            )
            .opacity(calm)
            Canvas { context, size in
                let scene = SwampLandscape(size: size, horizon: horizon, calm: calm)
                scene.drawSky(in: &context)
            }
            SwampLand(horizon: horizon)
            // Slow drifting only: twenty times a second is enough.
            TimelineView(.animation(minimumInterval: 1 / 20, paused: isResting)) { timeline in
                let time = isResting ? 0 : timeline.date.timeIntervalSinceReferenceDate
                Canvas { context, size in
                    let scene = SwampLandscape(size: size, horizon: horizon, calm: calm)
                    scene.drawMoonlight(in: &context)
                    scene.drawMist(in: &context, time: time)
                    scene.drawFireflies(in: &context, time: time)
                }
            }
        }
        .accessibilityHidden(true)
    }
}

/// What never changes through the night, in a view of its own: it isn't drawn again as the baby calms.
private struct SwampLand: View {
    let horizon: CGFloat

    var body: some View {
        Canvas { context, size in
            SwampLandscape(size: size, horizon: horizon, calm: 0).drawLand(in: &context)
        }
    }
}

private struct SwampLandscape {
    let size: CGSize
    let horizon: CGFloat
    let calm: Double
    /// The drawing's own unit: 1 on a 390-point wide iPhone.
    private var unit: CGFloat { min(1.6, max(0.8, min(size.width, size.height) / 390)) }

    private var moon: CGPoint { CGPoint(x: size.width * 0.75, y: max(60 * unit, horizon * 0.54)) }

    func drawSky(in context: inout GraphicsContext) {
        drawStars(in: &context)
        drawMoon(at: moon, in: &context)
    }

    func drawLand(in context: inout GraphicsContext) {
        drawHills(in: &context)
        drawWater(in: &context)
        drawWillow(in: &context)
    }

    private func drawStars(in context: inout GraphicsContext) {
        for index in 0..<60 {
            let side: CGFloat = index.isMultiple(of: 5) ? 3 : 1.8
            let spot = CGPoint(
                x: CGFloat((index * 97) % 391) / 391 * size.width, y: CGFloat((index * 53) % 331) / 331 * horizon * 0.86
            )
            context.fill(
                Path(ellipseIn: CGRect(x: spot.x, y: spot.y, width: side, height: side)),
                with: .color(.white.opacity(0.2 + 0.6 * calm))
            )
        }
    }

    private func drawMoon(at centre: CGPoint, in context: inout GraphicsContext) {
        let glow = 150 * unit
        context.fill(
            circle(centre, glow),
            with: .radialGradient(
                Gradient(colors: [SwampPalette.moon.opacity(0.25 + 0.25 * calm), .clear]), center: centre,
                startRadius: 30 * unit, endRadius: glow
            )
        )
        context.fill(circle(centre, 46 * unit), with: .color(SwampPalette.moon.opacity(0.75 + 0.25 * calm)))
        context.fill(circle(centre.moved(-17 * unit, -13 * unit), 8 * unit), with: .color(SwampPalette.crater.opacity(0.5)))
        context.fill(circle(centre.moved(17 * unit, 18 * unit), 5 * unit), with: .color(SwampPalette.crater.opacity(0.5)))
    }

    private func drawHills(in context: inout GraphicsContext) {
        for (height, turns, color) in [(50.0, 1.25, SwampPalette.hillFar), (22, 2.1, SwampPalette.hillNear)] {
            let path = Path { path in
                path.move(to: CGPoint(x: 0, y: horizon + 2))
                for step in 0...60 {
                    let across = Double(step) / 60
                    let rise = height + SwampMotion.wave(across * turns) * 12 + SwampMotion.wave(across * turns * 2.7 + 0.2) * 6
                    path.addLine(to: CGPoint(x: across * size.width, y: horizon - rise * unit))
                }
                path.addLine(to: CGPoint(x: size.width, y: horizon + 2))
            }
            context.fill(path, with: .color(color))
        }
    }

    private func drawWater(in context: inout GraphicsContext) {
        let water = CGRect(x: 0, y: horizon, width: size.width, height: max(0, size.height - horizon))
        context.fill(
            Path(water),
            with: .linearGradient(
                Gradient(colors: [SwampPalette.waterTop, SwampPalette.waterDeep]),
                startPoint: CGPoint(x: 0, y: water.minY), endPoint: CGPoint(x: 0, y: water.maxY)
            )
        )
    }

    /// The moon on the water.
    func drawMoonlight(in context: inout GraphicsContext) {
        for index in 0..<6 {
            let width = CGFloat(90 - index * 11) * unit
            let line = CGRect(
                x: moon.x + CGFloat(index % 2) * 8 - width / 2, y: horizon + CGFloat(14 + index * 11) * unit, width: width,
                height: 3
            )
            context.fill(Capsule().path(in: line), with: .color(SwampPalette.moon.opacity(0.12 + 0.2 * calm)))
        }
    }

    /// Hanging over the top left corner.
    private func drawWillow(in context: inout GraphicsContext) {
        let lengths: [CGFloat] = [130, 190, 110, 160, 215, 140, 175]
        for (layer, color) in SwampPalette.willow.enumerated() {
            let row = CGFloat(layer)
            for index in 0..<(9 - layer) {
                let place = CGFloat(index)
                let strand = CGRect(
                    x: (place * 19 + row * 7 - 12) * unit, y: (62 - place * place * 0.7 - row * 6) * unit, width: 7 * unit,
                    height: lengths[(index * 3 + layer * 2) % 7] * (1 - row * 0.12) * unit
                )
                context.fill(
                    Capsule().path(in: strand),
                    with: .linearGradient(
                        Gradient(colors: [color, color.opacity(0.35)]), startPoint: CGPoint(x: 0, y: strand.minY),
                        endPoint: CGPoint(x: 0, y: strand.maxY)
                    )
                )
            }
            for index in 0..<7 {
                let place = CGFloat(index)
                let centre = CGPoint(x: (place * 27 - 14) * unit, y: (34 - row * 13 - place * 2) * unit)
                context.fill(circle(centre, (39 - place * 2.5) * unit), with: .color(color))
            }
        }
    }

    /// Soft patches with no blur, so drawing them again costs little.
    func drawMist(in context: inout GraphicsContext, time: TimeInterval) {
        let strength = 0.6 * (1 - calm) + 0.04
        for index in 0..<6 {
            let drift = SwampMotion.wave(time / 23 + Double(index) * 0.37) * 26
            let radius = 190 * unit
            let centre = CGPoint(
                x: (CGFloat((index * 130) % 420) / 420) * size.width + drift, y: horizon + CGFloat(index * 48 - 90) * unit
            )
            var patch = context
            patch.translateBy(x: centre.x, y: centre.y)
            patch.scaleBy(x: 1, y: 0.28)
            patch.fill(
                circle(.zero, radius),
                with: .radialGradient(
                    Gradient(colors: [SwampPalette.mist.opacity(strength), SwampPalette.mist.opacity(0)]), center: .zero,
                    startRadius: 0, endRadius: radius
                )
            )
        }
    }

    func drawFireflies(in context: inout GraphicsContext, time: TimeInterval) {
        let count = 24
        for index in 0..<count {
            // Each one has the calm it lights up at, and fades in.
            let lit = min(1, max(0, calm * Double(count) + 3 - Double(index)))
            guard lit > 0 else { continue }
            let phase = Double(index) * 0.37
            let isOverWater = index % 3 == 2
            let above = horizon * (0.72 + CGFloat((index * 47) % 130) / 520)
            let below = horizon + (size.height - horizon) * (0.35 + CGFloat((index * 31) % 60) / 100)
            let spot = CGPoint(
                x: CGFloat((index * 83) % 337 + 26) / 390 * size.width + SwampMotion.wave(time / 9 + phase) * 14,
                y: (isOverWater ? below : above) + SwampMotion.wave(time / 7 + phase * 2) * 10
            )
            let glow = lit * (0.7 + 0.3 * SwampMotion.wave(time / 2.6 + phase))
            context.fill(
                circle(spot, 11 * unit),
                with: .radialGradient(
                    Gradient(colors: [SwampPalette.firefly.opacity(0.55 * glow), .clear]), center: spot, startRadius: 0,
                    endRadius: 11 * unit
                )
            )
            context.fill(circle(spot, 2.5 * unit), with: .color(SwampPalette.firefly.opacity(glow)))
        }
    }

    private func circle(_ centre: CGPoint, _ radius: CGFloat) -> Path {
        Path(ellipseIn: CGRect(x: centre.x - radius, y: centre.y - radius, width: radius * 2, height: radius * 2))
    }
}

private extension CGPoint {
    func moved(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: self.x + x, y: self.y + y) }
}

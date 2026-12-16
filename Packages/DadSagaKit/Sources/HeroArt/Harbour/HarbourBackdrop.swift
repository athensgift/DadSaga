import SwiftUI

/// The Harbour at dusk, filling the screen behind `HarbourStage` (ADR-0136 §2). The mist opens as the evening goes on.
/// There is no ship, and no light far away that could be one: only the dad says when the child is born (ADR-0053).
public struct HarbourBackdrop: View, @MainActor Animatable {
    private var clearing: Double
    private let horizon: CGFloat
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    /// - Parameters:
    ///   - clearing: 0 in thick mist, 1 with the mist open.
    ///   - horizon: where the sea begins, from the top.
    public init(clearing: Double, horizon: CGFloat) {
        self.clearing = min(1, max(0, clearing))
        self.horizon = horizon
    }

    public var animatableData: Double {
        get { clearing }
        set { clearing = newValue }
    }

    public var body: some View {
        let isResting = reduceMotion || isStill
        ZStack {
            Canvas { context, size in
                let scene = HarbourLandscape(size: size, horizon: horizon, clearing: clearing)
                scene.drawSky(in: &context)
                scene.drawLand(in: &context)
                scene.drawSea(in: &context)
            }
            // Slow drifting only: twenty times a second is enough.
            TimelineView(.animation(minimumInterval: 1 / 20, paused: isResting)) { timeline in
                let time = isResting ? 0 : timeline.date.timeIntervalSinceReferenceDate
                Canvas { context, size in
                    let scene = HarbourLandscape(size: size, horizon: horizon, clearing: clearing)
                    scene.drawGlints(in: &context, time: time)
                    scene.drawMist(in: &context, time: time)
                }
            }
        }
        .accessibilityHidden(true)
    }
}

private struct HarbourLandscape {
    let size: CGSize
    let horizon: CGFloat
    let clearing: Double
    /// The drawing's own unit: 1 on a 390-point wide iPhone.
    private var unit: CGFloat { min(1.6, max(0.8, min(size.width, size.height) / 390)) }
    /// Where the sun went down.
    private var sunset: CGPoint { CGPoint(x: size.width * 0.52, y: horizon) }

    // MARK: Sky

    func drawSky(in context: inout GraphicsContext) {
        let whole = Path(CGRect(x: 0, y: 0, width: size.width, height: horizon + 1))
        for (colors, strength) in [(HarbourPalette.skyMisty, 1), (HarbourPalette.sky, clearing)] {
            var layer = context
            layer.opacity = strength
            layer.fill(whole, with: .linearGradient(
                Gradient(colors: colors), startPoint: .zero, endPoint: CGPoint(x: 0, y: horizon)
            ))
        }
        drawStars(in: &context)
        drawAfterglow(in: &context)
        drawClouds(in: &context)
    }

    /// The first ones, high up.
    private func drawStars(in context: inout GraphicsContext) {
        for index in 0..<22 {
            let side: CGFloat = index.isMultiple(of: 5) ? 2.8 : 1.7
            let height = CGFloat((index * 53) % 331) / 331
            let spot = CGRect(
                x: CGFloat((index * 97) % 391) / 391 * size.width, y: height * horizon * 0.5, width: side, height: side
            )
            context.fill(Path(ellipseIn: spot), with: .color(.white.opacity((0.1 + 0.6 * clearing) * (1 - height * 0.7))))
        }
    }

    private func drawAfterglow(in context: inout GraphicsContext) {
        let reach = 210 * unit
        var glow = context
        glow.clip(to: Path(CGRect(x: 0, y: 0, width: size.width, height: horizon)))
        glow.translateBy(x: sunset.x, y: sunset.y)
        glow.scaleBy(x: 1.5, y: 0.62)
        glow.fill(circle(.zero, reach), with: .radialGradient(
            Gradient(colors: [HarbourPalette.afterglow.opacity(0.35 + 0.5 * clearing), HarbourPalette.afterglow.opacity(0)]),
            center: .zero, startRadius: 0, endRadius: reach
        ))
    }

    /// Long and flat, lit from under.
    private func drawClouds(in context: inout GraphicsContext) {
        // Where each is, as parts of the sky, and how long.
        let clouds: [(place: CGPoint, width: CGFloat)] = [
            (CGPoint(x: 0.16, y: 0.50), 150), (CGPoint(x: 0.80, y: 0.38), 190), (CGPoint(x: 0.55, y: 0.64), 120),
            (CGPoint(x: 0.05, y: 0.74), 130), (CGPoint(x: 0.92, y: 0.70), 120)
        ]
        for cloud in clouds {
            let centre = CGPoint(x: cloud.place.x * size.width, y: cloud.place.y * horizon)
            for (layer, color) in [HarbourPalette.cloudShade, HarbourPalette.cloud].enumerated() {
                let drop = CGFloat(layer) * 5 * unit
                let strength = (layer == 0 ? 0.35 : 0.42) * (0.35 + 0.65 * clearing)
                for (index, part) in [(0.0, 1.0), (-0.22, 0.5), (0.26, 0.42)].enumerated() {
                    let width = cloud.width * part.1 * unit * (layer == 0 ? 1 : 0.86)
                    let bar = CGRect(
                        x: centre.x + part.0 * cloud.width * unit - width / 2,
                        y: centre.y + drop - CGFloat(index) * 6 * unit, width: width, height: 8 * unit
                    )
                    context.fill(Capsule().path(in: bar), with: .color(color.opacity(strength)))
                }
            }
        }
    }

    // MARK: Land and sea

    /// Low headlands on both sides, with the open sea between them.
    func drawLand(in context: inout GraphicsContext) {
        drawHills(-0.2...0.46, height: 34, HarbourPalette.hillFar, in: &context)
        drawHills(-0.25...0.26, height: 25, HarbourPalette.hillNear, in: &context)
        drawHills(0.74...1.3, height: 30, HarbourPalette.hillFar, in: &context)
    }

    /// One headland, over `span` of the width.
    private func drawHills(
        _ span: ClosedRange<CGFloat>, height: CGFloat, _ color: Color, in context: inout GraphicsContext
    ) {
        let path = Path { path in
            path.move(to: CGPoint(x: span.lowerBound * size.width, y: horizon + 1))
            for step in 0...40 {
                let along = CGFloat(step) / 40
                let swell = 4 * along * (1 - along)
                let rise = swell * (height + CGFloat(GameMotion.wave(Double(along) * 2.3)) * 4)
                path.addLine(to: CGPoint(
                    x: (span.lowerBound + (span.upperBound - span.lowerBound) * along) * size.width, y: horizon - rise * unit
                ))
            }
            path.addLine(to: CGPoint(x: span.upperBound * size.width, y: horizon + 1))
        }
        context.fill(path, with: .color(color.opacity(0.45 + 0.5 * clearing)))
    }

    func drawSea(in context: inout GraphicsContext) {
        let sea = CGRect(x: 0, y: horizon, width: size.width, height: max(0, size.height - horizon))
        // Deep by the pier, not only at the foot of the screen.
        context.fill(Path(sea), with: .linearGradient(
            Gradient(colors: [HarbourPalette.seaTop, HarbourPalette.seaMiddle, HarbourPalette.seaDeep]),
            startPoint: CGPoint(x: 0, y: horizon), endPoint: CGPoint(x: 0, y: horizon + min(sea.height, 260 * unit))
        ))
    }

    /// The last of the light on the water.
    func drawGlints(in context: inout GraphicsContext, time: TimeInterval) {
        for index in 0..<16 {
            let down = CGFloat(index)
            let drift = CGFloat(GameMotion.wave(time / 6 + Double(index) * 0.31)) * 6
            let width = (70 - down * 2.6) * unit * (index.isMultiple(of: 2) ? 1 : 0.55)
            let side = CGFloat((index * 37) % 23 - 11) * (1 + down * 0.35)
            let line = CGRect(
                x: sunset.x + side * unit + drift - width / 2, y: horizon + (4 + down * 5.2 + down * down * 0.2) * unit,
                width: width, height: 2.4
            )
            context.fill(
                Capsule().path(in: line),
                with: .color(HarbourPalette.glint.opacity((0.16 + 0.4 * clearing) * (1 - Double(index) / 20)))
            )
        }
    }

    // MARK: Mist

    /// Soft patches with no blur, so drawing them again costs little. It lies on the water and opens from the middle.
    func drawMist(in context: inout GraphicsContext, time: TimeInterval) {
        for index in 0..<9 {
            let isLeft = index.isMultiple(of: 2)
            let drift = CGFloat(GameMotion.wave(time / 23 + Double(index) * 0.37)) * 22
            let aside = CGFloat(clearing) * (isLeft ? -0.3 : 0.3) * size.width
            let radius = 190 * unit
            let centre = CGPoint(
                x: CGFloat((index * 137) % 420) / 420 * size.width + drift + aside,
                y: horizon + CGFloat((index * 31) % 88 - 46) * unit
            )
            let strength = 0.55 * (1 - clearing) + 0.07
            var patch = context
            patch.translateBy(x: centre.x, y: centre.y)
            patch.scaleBy(x: 1, y: 0.24)
            patch.fill(circle(.zero, radius), with: .radialGradient(
                Gradient(colors: [HarbourPalette.mist.opacity(strength), HarbourPalette.mist.opacity(0)]), center: .zero,
                startRadius: 0, endRadius: radius
            ))
        }
    }

    private func circle(_ centre: CGPoint, _ radius: CGFloat) -> Path {
        Path(ellipseIn: CGRect(x: centre.x - radius, y: centre.y - radius, width: radius * 2, height: radius * 2))
    }
}

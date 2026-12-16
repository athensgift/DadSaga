import SwiftUI

/// The drops that land on the inside of the screen and run down it (ADR-0143 §2). Small, pale and see-through: the picture
/// under them never lightens or darkens as a whole.
public struct NoLandGlass: View {
    public struct Splash: Equatable, Identifiable, Sendable {
        public let id: Int
        /// From 1 to 4, the goat's.
        public let strength: Int
        public let start: Date

        public init(id: Int, strength: Int, start: Date) {
            self.id = id
            self.strength = strength
            self.start = start
        }
    }

    /// How long a drop is there.
    public static let seconds = 3.0

    private let splashes: [Splash]
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// The caller takes a splash away once its `seconds` have passed: until then the glass is drawn again and again.
    public init(splashes: [Splash]) {
        self.splashes = splashes
    }

    public var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: splashes.isEmpty)) { timeline in
            Canvas { context, size in
                for splash in splashes {
                    let age = timeline.date.timeIntervalSince(splash.start)
                    if age >= 0, age < Self.seconds { draw(splash, age: age, in: &context, size) }
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private func draw(_ splash: Splash, age: Double, in context: inout GraphicsContext, _ size: CGSize) {
        for index in 0..<(4 + splash.strength * 6) {
            let seed = index * 53 + splash.id * 97
            let landing = Double(seed % 11) / 40
            guard age > landing else { continue }
            let radius = 3 + Double(seed % 13) * 0.65
            // A small one holds on for longer. With Reduce Motion they fade where they are.
            let wait = 0.35 + Double(seed % 7) * 0.12, run = max(0, age - landing - wait)
            let down = reduceMotion ? 0 : run * run * 34 * (0.5 + radius / 12)
            let place = CGPoint(
                x: Double((seed * 131) % 1009) / 1009 * size.width,
                y: Double((seed * 271) % 1013) / 1013 * size.height * 0.85 + down
            )
            let fade = min(1, (Self.seconds - age) / 0.9)
            let length = radius * (2.1 + min(1.6, down / 60))
            let drop = CGRect(x: place.x - radius, y: place.y - length / 2, width: radius * 2, height: length)
            if down > 4 {
                var trail = Path()
                trail.move(to: CGPoint(x: place.x, y: place.y - min(down, 46)))
                trail.addLine(to: place)
                context.stroke(trail, with: .color(NoLandPalette.waterLight.opacity(0.35 * fade)),
                               style: StrokeStyle(lineWidth: radius * 0.8, lineCap: .round))
            }
            context.fill(Path(ellipseIn: drop), with: .linearGradient(
                Gradient(colors: [NoLandPalette.waterShade.opacity(0.5 * fade), NoLandPalette.waterLight.opacity(0.75 * fade)]),
                startPoint: CGPoint(x: 0, y: drop.minY), endPoint: CGPoint(x: 0, y: drop.maxY)
            ))
            context.fill(Path(ellipseIn: CGRect(
                x: place.x - radius * 0.5, y: place.y - length * 0.3, width: radius * 0.55, height: radius * 0.55
            )), with: .color(.white.opacity(0.8 * fade)))
        }
    }
}

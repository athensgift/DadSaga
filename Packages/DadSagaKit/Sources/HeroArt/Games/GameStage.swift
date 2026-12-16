import SwiftUI

/// The measures of the drawing a world's game stands on: its own canvas, fitted to the width and standing on the bottom
/// edge of the room it is given (ADR-0136 §2).
public enum GameStage {
    static let designSize = CGSize(width: 390, height: 300)
    /// How wide the canvas is, in its own units.
    public static var width: Double { designSize.width }
    /// Room above the drawing for the tallest hat, a bulb over a turban. Only the place behind shows there.
    static let headroom: CGFloat = 52
    /// Where the water begins, from the top of the canvas.
    static let waterline: CGFloat = 88

    /// How far down a stage of `size` the water begins, for the game's backdrop.
    public static func horizon(in size: CGSize) -> CGFloat {
        size.height - (designSize.height - waterline) * scale(in: size)
    }

    /// How wide the drawing is in a stage of `size`.
    public static func width(in size: CGSize) -> CGFloat { designSize.width * scale(in: size) }

    /// A finger at `point` in a stage of `size`, in the canvas's own units.
    public static func place(of point: CGPoint, in size: CGSize) -> CGPoint {
        let scale = scale(in: size)
        guard scale > 0 else { return .zero }
        return CGPoint(
            x: designSize.width / 2 + (point.x - size.width / 2) / scale,
            y: designSize.height + (point.y - size.height) / scale
        )
    }

    fileprivate static func scale(in size: CGSize) -> CGFloat {
        min(size.width / designSize.width, size.height / (designSize.height + headroom))
    }
}

/// Fits a game's canvas into the room it is given, drawn again with every frame while it moves.
struct GameCanvas<Scene: View>: View {
    /// Nothing moves: Reduce Motion, or a picture that must come out the same every time.
    let isResting: Bool
    /// The hour of the game's place, for the figures' colours: the same whatever the phone's appearance.
    var light = ColorScheme.dark
    /// The scene at a time, or at rest for `nil`.
    @ViewBuilder let scene: (TimeInterval?) -> Scene

    var body: some View {
        GeometryReader { proxy in
            TimelineView(.animation(paused: isResting)) { context in
                scene(isResting ? nil : context.date.timeIntervalSinceReferenceDate)
            }
            .frame(width: GameStage.designSize.width, height: GameStage.designSize.height)
            .scaleEffect(GameStage.scale(in: proxy.size), anchor: .bottom)
            // Centred, on the bottom edge.
            .frame(width: proxy.size.width, height: proxy.size.height, alignment: .bottom)
        }
        .environment(\.colorScheme, light)
    }
}

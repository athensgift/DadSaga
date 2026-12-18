import DesignSystem
import SwiftUI

/// The wordless Swamp on a full screen: the night from edge to edge, the raft with the dad, the baby and the cot, and the
/// water in front with its frogs.
public struct SwampLullabyStage: View {
    private let cast: SwampCast
    private let scene: SwampLullaby
    private let size: CGSize

    public init(cast: SwampCast, scene: SwampLullaby, size: CGSize) {
        self.cast = cast
        self.scene = scene
        self.size = size
    }

    public var body: some View {
        let fit = SwampLullaby.fit(in: size)
        ZStack(alignment: .topLeading) {
            SwampLullabyPlace(layer: .sky, size: size).equatable()
            moving { $0.drawSky(in: &$1) }
            SwampLullabyPlace(layer: .land, size: size).equatable()
            moving { $0.drawFarWater(in: &$1) }
            SwampLullabyPlace(layer: .raft, size: size).equatable()
            people
                .frame(width: SwampLullaby.size.width, height: SwampLullaby.size.height)
                .scaleEffect(fit.scale, anchor: .topLeading)
                .offset(x: fit.origin.x, y: fit.origin.y)
            moving { $0.drawNearWater(in: &$1) }
        }
        .frame(width: size.width, height: size.height, alignment: .topLeading)
        .environment(\.colorScheme, .dark)
        .accessibilityHidden(true)
    }

    private func moving(_ draw: @escaping (SwampLullabyNight, inout GraphicsContext) -> Void) -> some View {
        let night = SwampLullabyNight(visible: SwampLullaby.visible(in: size), scene: scene)
        return Canvas { context, size in
            let fit = SwampLullaby.fit(in: size)
            context.translateBy(x: fit.origin.x, y: fit.origin.y)
            context.scaleBy(x: fit.scale, y: fit.scale)
            draw(night, &context)
        }
        .frame(width: size.width, height: size.height)
    }

    private var people: some View {
        let art = SwampLullabyArt(cast: cast, scene: scene)
        let way = scene.isInCot ? 1 : scene.carried, lying = SwampTurn.ease(way, 0.55, 1)
        return ZStack {
            GameLantern(flicker: 0.5 + GameMotion.wave(scene.drift / 3.1) * 0.5, light: 1 - 0.3 * scene.sleep)
                .position(x: 352, y: 268)
            shadow(width: 96 + scene.near * 26).position(x: art.shade, y: 437)
            ArtView(node: art.dad).frame(width: SwampLullaby.size.width, height: SwampLullaby.size.height)
            cot(.back)
            Ellipse().fill(.black.opacity(0.13 * lying)).frame(width: 128, height: 8)
                .position(x: SwampLullaby.pillowless.x + 36, y: SwampLullaby.cot.y + 22)
            ArtView(node: art.held).frame(width: SwampLullaby.size.width, height: SwampLullaby.size.height)
            nearBars(clear: SwampTurn.ease(way, 0.35, 0.8))
            cot(.front)
        }
    }

    /// The near side's bars, whole round the baby; in front of it they fade, down to the mattress, so that nothing crosses
    /// its face. The rail and the bars' feet stay: the cot is closed.
    private func nearBars(clear: Double) -> some View {
        let scale = SwampLullaby.cotScale, centre = SwampLullaby.cot
        return ForEach(0..<13, id: \.self) { index in
            let x = centre.x + (Double(index) + 0.5 - 6.5) * 158 / 13 * scale
            let shown = 1 - clear * SwampTurn.ease(x, 228, 240) * (1 - SwampTurn.ease(x, 364, 372))
            Capsule().fill(LinearGradient(stops: [
                .init(color: GamePalette.wood.opacity(0.85 * shown), location: 0.7),
                .init(color: GamePalette.wood.opacity(0.85), location: 0.82)
            ], startPoint: .top, endPoint: .bottom))
            .frame(width: 3.6 * scale, height: 74 * scale)
            .position(x: x, y: centre.y + 2 * scale)
        }
    }

    private func shadow(width: CGFloat) -> some View {
        Ellipse().fill(.black.opacity(0.28)).frame(width: width, height: 13)
    }

    private func cot(_ layer: GameCot.Layer) -> some View {
        GameCot(layer: layer).scaleEffect(SwampLullaby.cotScale)
            .position(x: SwampLullaby.cot.x, y: SwampLullaby.cot.y)
    }
}

/// What never moves, drawn once for a size.
private struct SwampLullabyPlace: View, Equatable {
    enum Layer { case sky, land, raft }
    let layer: Layer
    let size: CGSize

    nonisolated static func == (one: Self, other: Self) -> Bool { one.layer == other.layer && one.size == other.size }

    var body: some View {
        Canvas { context, size in
            let fit = SwampLullaby.fit(in: size)
            context.translateBy(x: fit.origin.x, y: fit.origin.y)
            context.scaleBy(x: fit.scale, y: fit.scale)
            let land = SwampLullabyLand(visible: SwampLullaby.visible(in: size))
            switch layer {
            case .sky: land.drawSky(in: &context)
            case .land: land.drawLand(in: &context)
            case .raft: land.drawRaft(in: &context)
            }
        }
        .frame(width: size.width, height: size.height)
    }
}

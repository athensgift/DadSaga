#if os(iOS)
import HeroArt
import SwiftUI

struct PlainsToy: View {
    let cast: PlainsCast
    @State private var meadow = Meadow()

    var body: some View {
        // The grass fills the screen, so the whole picture is behind: there is no strip under it.
        ToyScreen(toy: meadow, height: 1, place: Self.place) { _ in
            GeometryReader { proxy in
                Picture(cast: cast, meadow: meadow)
                    .onChange(of: proxy.size, initial: true) { meadow.lay(proxy.size) }
                    .onAppear { ToyShader.plainsTurf.warmUp() }
            }
        } picture: { _ in
            Color.clear
        } front: {
            EmptyView()
        }
    }

    /// The stage is the whole screen, as the meadow is.
    private static func place(_ point: CGPoint, in stage: CGSize) -> CGPoint {
        let unit = PlainsMeadow.unit(in: stage)
        return CGPoint(x: point.x / unit, y: point.y / unit)
    }
}

private struct Picture: View {
    let cast: PlainsCast
    let meadow: Meadow

    var body: some View {
        PlainsMeadow(grass: meadow.turf.grass, passes: ToyShader.plainsTurf.compiled, cast: cast, scene: meadow.scene)
    }
}
#endif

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
            }
        } picture: { _ in
            Color.clear
        } front: {
            EmptyView()
        }
    }

    private static func place(_ point: CGPoint, in stage: CGSize) -> CGPoint {
        // `ToyScreen` gives a stage on its side a little less than the screen's height.
        let screen = CGSize(width: stage.width, height: stage.width > stage.height / 0.97 ? stage.height / 0.97 : stage.height)
        let unit = PlainsMeadow.unit(in: screen)
        return CGPoint(x: point.x / unit, y: point.y / unit)
    }
}

private struct Picture: View {
    let cast: PlainsCast
    let meadow: Meadow

    var body: some View { PlainsMeadow(turf: meadow.turf, cast: cast, scene: meadow.scene) }
}
#endif

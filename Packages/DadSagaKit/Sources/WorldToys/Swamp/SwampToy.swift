#if os(iOS)
import HeroArt
import SwiftUI

struct SwampToy: View {
    let cast: SwampCast
    @State private var night = Night()
    @Environment(\.scenePhase) private var phase

    var body: some View {
        ToyScreen(toy: night, height: 1, place: SwampLullaby.place(of:in:)) { _ in
            Color(red: 0.05, green: 0.1, blue: 0.2)
        } picture: { stage in
            Picture(cast: cast, night: night, size: stage.size)
                .onChange(of: stage.size, initial: true) { night.visible = SwampLullaby.visible(in: stage.size) }
        } front: {
            EmptyView()
        }
        .onChange(of: phase) { if phase != .active { night.tilt.stop() } }
        .onDisappear { night.tilt.stop() }
    }
}

private struct Picture: View {
    let cast: SwampCast
    let night: Night
    let size: CGSize

    var body: some View { SwampLullabyStage(cast: cast, scene: night.shown, size: size) }
}
#endif

#if os(iOS)
import HeroArt
import SwiftUI

struct PuddlesToy: View {
    let cast: NoLandCast
    @State private var yard = Yard()

    var body: some View {
        // Grass below the yard, for the thumb.
        ToyScreen(toy: yard, height: 0.81, place: GameStage.place(of:in:)) { stage in
            NoLandBackdrop(stage: stage)
        } picture: { stage in
            Picture(cast: cast, yard: yard, stage: stage)
        } front: {
            Glass(yard: yard)
        }
    }
}

private struct Picture: View {
    let cast: NoLandCast
    let yard: Yard
    let stage: CGRect

    var body: some View { NoLandStage(cast: cast, scene: yard.scene) }
}

private struct Glass: View {
    let yard: Yard
    @State private var splashes: [NoLandGlass.Splash] = []

    var body: some View {
        NoLandGlass(splashes: splashes)
            .onChange(of: yard.thrown?.id) {
                guard let thrown = yard.thrown else { return }
                let now = Date.now
                splashes.removeAll { now.timeIntervalSince($0.start) >= NoLandGlass.seconds }
                splashes.append(.init(id: thrown.id, strength: thrown.strength, start: now))
            }
            .task(id: splashes.last?.id) {
                try? await Task.sleep(for: .seconds(NoLandGlass.seconds))
                if !Task.isCancelled { splashes = [] }
            }
    }
}
#endif

import DesignSystem
import HeroArt
import SwiftUI

/// The picture and his finger on it, in a view of its own: the only one that reads what changes with every tick.
struct RainyDayPicture: View {
    let viewModel: RainyDayViewModel
    let cast: NoLandCast
    let spoken: String
    @Binding var stage: CGRect
    /// Back to `false` also when the system takes the touch away, which `onEnded` doesn't tell.
    @GestureState private var isTouching = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        NoLandStage(cast: cast, picture: viewModel.picture)
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { stage = $0 }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .updating($isTouching) { _, isTouching, _ in isTouching = true }
                    .onChanged { viewModel.touch(at: GameStage.place(of: $0.location, in: stage.size)) }
                    .onEnded { _ in viewModel.touchEnded() }
            )
            .padding(.top, DSSpacing.xl)
            .onChange(of: isTouching) { _, isTouching in
                if !isTouching { viewModel.touchLost() }
            }
            .onChange(of: reduceMotion, initial: true) { _, isOn in viewModel.movesInSteps = isOn }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(spoken)
            .accessibilityAddTraits(.isImage)
    }
}

/// The drops on the inside of the screen, over the picture and the words, which show through.
struct RainyDayGlass: View {
    let viewModel: RainyDayViewModel
    @State private var splashes: [NoLandGlass.Splash] = []

    var body: some View {
        NoLandGlass(splashes: splashes)
            .onChange(of: viewModel.thrown) { _, thrown in
                guard let thrown else { return }
                let now = Date.now
                splashes.removeAll { now.timeIntervalSince($0.start) >= NoLandGlass.seconds }
                splashes.append(NoLandGlass.Splash(id: thrown.id, strength: thrown.strength, start: now))
            }
            // Until the last drop has run down, and then nothing is drawn.
            .task(id: splashes.last?.id) {
                try? await Task.sleep(for: .seconds(NoLandGlass.seconds))
                if !Task.isCancelled { splashes = [] }
            }
    }
}

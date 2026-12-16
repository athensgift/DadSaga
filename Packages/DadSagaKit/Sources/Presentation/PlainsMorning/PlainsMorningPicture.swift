import DesignSystem
import HeroArt
import SwiftUI

/// The picture and his finger on it, in a view of its own: the only one that reads what changes with every tick.
struct PlainsMorningPicture: View {
    let viewModel: PlainsMorningViewModel
    let cast: PlainsCast
    let spoken: String
    @Binding var stage: CGRect
    /// Back to `false` also when the system takes the touch away, which `onEnded` doesn't tell.
    @GestureState private var isTouching = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        PlainsStage(cast: cast, picture: viewModel.picture)
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { stage = $0 }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .updating($isTouching) { _, isTouching, _ in isTouching = true }
                    .onChanged { drag in
                        viewModel.touch(at: GameStage.place(of: drag.location, in: stage.size))
                    }
            )
            .padding(.top, DSSpacing.xl)
            .onChange(of: isTouching) { _, isTouching in
                if !isTouching { viewModel.touchEnded() }
            }
            .onChange(of: reduceMotion, initial: true) { _, isOn in viewModel.movesInSteps = isOn }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(spoken)
            .accessibilityAddTraits(.isImage)
    }
}

import DesignSystem
import HeroArt
import SwiftUI

/// The picture and his finger on it, in a view of its own: the only one that reads what changes with every tick.
struct HarbourEveningPicture: View {
    let viewModel: HarbourEveningViewModel
    let dad: GameDad
    let spoken: String
    @Binding var stage: CGRect
    /// Back to `false` also when the system takes the touch away, which `onEnded` doesn't tell.
    @GestureState private var isTouching = false
    @State private var finger = CGPoint.zero

    var body: some View {
        HarbourStage(dad: dad, picture: viewModel.picture.art, lamps: viewModel.lamps, gullHasNest: viewModel.gullHasNest) {
            viewModel.teddySatDown()
        }
        .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { stage = $0 }
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .updating($isTouching) { _, isTouching, _ in isTouching = true }
                .onChanged { drag in
                    finger = drag.location
                    viewModel.touch(at: GameStage.place(of: drag.location, in: stage.size))
                }
        )
        .overlay { GameNoteTrail(note: viewModel.notes, finger: finger) }
        .padding(.top, DSSpacing.xl)
        .onChange(of: isTouching) { _, isTouching in
            if !isTouching { viewModel.touchEnded() }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spoken)
        .accessibilityAddTraits(.isImage)
    }
}

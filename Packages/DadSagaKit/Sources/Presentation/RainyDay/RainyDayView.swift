import DesignSystem
import HeroArt
import SwiftUI

/// The rainy day in the Land of No, full screen (ADR-0143): the porch and the yard, and the words and buttons for them.
struct RainyDayView: View {
    @State var viewModel: RainyDayViewModel
    let onClose: () -> Void

    var body: some View {
        // Nothing here reads `picture`, which changes 30 times a second: only the picture's own view does.
        GameScreen(game: viewModel, page: \.spoken, light: .light, onClose: onClose) { scene, stage in
            RainyDayPicture(viewModel: viewModel, cast: NoLandCast(viewModel.players), spoken: scene.spoken, stage: stage)
        } controls: { scene in
            controls(scene)
        } backdrop: { stage in
            NoLandBackdrop(stage: stage)
        }
        .overlay { RainyDayGlass(viewModel: viewModel).ignoresSafeArea() }
    }

    @ViewBuilder
    private func controls(_ scene: RainyDayScene) -> some View {
        if let help = scene.help {
            GameHelpView(help: help) { viewModel.act() }
        }
        if let bigSplash = scene.bigSplash {
            Button(bigSplash) { viewModel.bigSplash() }
                .font(DSFont.headline)
                .buttonStyle(.bordered)
        }
        if let ending = scene.ending {
            GameEndingButtons(ending: ending, onLeave: onClose) { viewModel.anotherDay() }
        }
    }
}

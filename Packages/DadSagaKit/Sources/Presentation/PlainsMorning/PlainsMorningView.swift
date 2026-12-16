import HeroArt
import SwiftUI

/// The Plains' morning, full screen (ADR-0140): the lawn, and the words and buttons for what they do on it.
struct PlainsMorningView: View {
    @State var viewModel: PlainsMorningViewModel
    let onClose: () -> Void

    var body: some View {
        // Nothing here reads `picture`, which changes 30 times a second: only the picture's own view does.
        GameScreen(game: viewModel, page: \.spoken, light: .light, onClose: onClose) { scene, stage in
            PlainsMorningPicture(
                viewModel: viewModel, cast: PlainsCast(viewModel.players), spoken: scene.spoken, stage: stage
            )
        } controls: { scene in
            controls(scene)
        } backdrop: { stage in
            PlainsBackdrop(stage: stage)
        }
    }

    @ViewBuilder
    private func controls(_ scene: PlainsMorningScene) -> some View {
        if let help = scene.help {
            GameHelpView(help: help) { viewModel.act() }
        }
        if !scene.ways.isEmpty {
            GameChoiceGrid(choices: scene.ways) { viewModel.setOff($0) }
        }
        if let ending = scene.ending {
            GameEndingButtons(ending: ending, onLeave: onClose) { viewModel.anotherMorning() }
        }
    }
}

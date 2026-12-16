import DesignSystem
import HeroArt
import SwiftUI

/// The Swamp's night, full screen (ADR-0133): the deck, and the words and buttons for the baby on it.
struct SwampNightView: View {
    @State var viewModel: SwampNightViewModel
    let onClose: () -> Void

    var body: some View {
        // Nothing here reads the swing, the nappy or the bottle, which change 30 times a second: only the picture does.
        GameScreen(game: viewModel, page: \.picture, onClose: onClose) { scene, stage in
            SwampNightPicture(viewModel: viewModel, cast: SwampCast(viewModel.players), scene: scene, stage: stage)
        } controls: { scene in
            controls(scene)
        } backdrop: { stage in
            // The water meets the deck.
            SwampBackdrop(calm: viewModel.calm, horizon: stage.minY + GameStage.horizon(in: stage.size))
                .motion(.easeInOut(duration: 0.8), value: viewModel.calm)
        }
    }

    @ViewBuilder
    private func controls(_ scene: SwampNightScene) -> some View {
        if let help = scene.help {
            GameHelpView(help: help) { viewModel.act() }
        }
        if !scene.comforts.isEmpty {
            GameChoiceGrid(choices: scene.comforts) { viewModel.choose($0) }
                .disabled(!scene.canChoose)
                // Until then a tap on them is one on the card, and goes on.
                .allowsHitTesting(scene.canChoose)
                .opacity(scene.canChoose ? 1 : 0.45)
        }
        if let layDown = scene.layDown {
            PrimaryButton(layDown) { viewModel.layDown() }
        }
        if let ending = scene.ending {
            GameEndingButtons(ending: ending, onLeave: onClose) { viewModel.anotherNight() }
        }
    }
}

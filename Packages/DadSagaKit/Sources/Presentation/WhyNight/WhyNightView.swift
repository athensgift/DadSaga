import DesignSystem
import HeroArt
import SwiftUI

/// The night in the Kingdom of Why, full screen (ADR-0144): the child's room, and the words and buttons for the toys in it.
struct WhyNightView: View {
    @State var viewModel: WhyNightViewModel
    let onClose: () -> Void

    var body: some View {
        // Nothing here reads the toys, which change with every frame: only the picture's own view does.
        GameScreen(game: viewModel, page: \.spoken, onClose: onClose) { scene, stage in
            WhyNightPicture(viewModel: viewModel, cast: WhyCast(viewModel.players), spoken: scene.spoken, stage: stage)
        } controls: { scene in
            controls(scene)
        } backdrop: { stage in
            WhyBackdrop(stage: stage)
        }
    }

    @ViewBuilder
    private func controls(_ scene: WhyNightScene) -> some View {
        if let help = scene.help {
            GameHelpView(help: help) { viewModel.act() }
        }
        if !scene.things.isEmpty {
            GameChoiceGrid(choices: scene.things) { viewModel.take($0) }
        }
        if let askBack = scene.askBack {
            if askBack.isNext {
                PrimaryButton(askBack.title) { viewModel.askBack() }
            } else {
                // Always there and never pressing: quieter than his own answer.
                Button { viewModel.askBack() } label: {
                    Text(askBack.title)
                        .font(DSFont.subheadline)
                        .foregroundStyle(DSColor.accent)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
        if let ending = scene.ending {
            GameEndingButtons(ending: ending, onLeave: onClose) { viewModel.anotherNight() }
        }
    }
}

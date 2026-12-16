import DesignSystem
import HeroArt
import SwiftUI

/// The Harbour's evening, full screen (ADR-0137): the pier, and the words and buttons for the rehearsal on it.
struct HarbourEveningView: View {
    @State var viewModel: HarbourEveningViewModel
    let onClose: () -> Void
    @Environment(\.accessibilityVoiceOverEnabled) private var isVoiceOverOn
    @Environment(\.accessibilitySwitchControlEnabled) private var isSwitchControlOn

    var body: some View {
        // Nothing here reads `picture`, which changes 30 times a second: only the picture's own view does.
        GameScreen(game: viewModel, page: \.spoken, onClose: onClose) { scene, stage in
            HarbourEveningPicture(
                viewModel: viewModel, dad: GameDad(viewModel.player.dad), spoken: scene.spoken, stage: stage
            )
        } controls: { scene in
            controls(scene)
        } backdrop: { stage in
            // The sea meets the pier.
            HarbourBackdrop(clearing: viewModel.clearing, horizon: stage.minY + GameStage.horizon(in: stage.size))
                .animation(.easeInOut(duration: 1.6), value: viewModel.clearing)
        }
        .onChange(of: isVoiceOverOn, initial: true) { _, isOn in viewModel.isHeard = isOn }
        .onChange(of: isVoiceOverOn || isSwitchControlOn, initial: true) { _, isOn in viewModel.takesTime = isOn }
    }

    @ViewBuilder
    private func controls(_ scene: HarbourEveningScene) -> some View {
        if let help = scene.help {
            GameHelpView(help: help) { viewModel.act() }
        }
        if !scene.rehearsals.isEmpty {
            GameChoiceGrid(choices: scene.rehearsals) { viewModel.choose($0) }
        }
        if let enough = scene.enough {
            // Always there and never pressing: quieter than what he is doing.
            Button(enough) { viewModel.enough() }
                .font(DSFont.subheadline)
                .foregroundStyle(DSColor.accent)
                .buttonStyle(.plain)
                .frame(minHeight: 44)
        }
        if let ending = scene.ending {
            GameEndingButtons(ending: ending, onLeave: onClose) { viewModel.anotherEvening() }
        }
    }
}

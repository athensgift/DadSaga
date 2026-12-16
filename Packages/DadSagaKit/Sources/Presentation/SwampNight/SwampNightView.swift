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
            SwampBackdrop(calm: viewModel.calm, horizon: stage.minY + SwampStage.horizon(in: stage.size))
                .motion(.easeInOut(duration: 0.8), value: viewModel.calm)
        }
    }

    @ViewBuilder
    private func controls(_ scene: SwampNightScene) -> some View {
        if let help = scene.help { gesture(help) }
        if !scene.comforts.isEmpty {
            GameChoiceGrid(choices: scene.comforts) { viewModel.choose($0) }
        }
        if let layDown = scene.layDown {
            PrimaryButton(layDown) { viewModel.layDown() }
        }
        if let ending = scene.ending {
            PrimaryButton(ending.goodNight, action: onClose)
            Button { viewModel.anotherNight() } label: {
                Text(ending.another).font(DSFont.headline).frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            .buttonBorderShape(.capsule)
            .controlSize(.large)
        }
    }

    private func gesture(_ help: SwampNightScene.Help) -> some View {
        VStack(spacing: DSSpacing.s) {
            Text(help.hint)
                .font(DSFont.subheadline)
                .foregroundStyle(DSColor.textSecondary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            if let rockOnce = help.rockOnce {
                Button(rockOnce) { viewModel.rockOnce() }
                    .font(DSFont.headline)
                    .buttonStyle(.bordered)
            }
        }
    }
}

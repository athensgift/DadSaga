import DesignSystem
import HeroArt
import SwiftUI

/// The picture and his finger on it, in a view of its own: the only one that reads the toys, which change with every
/// frame.
struct WhyNightPicture: View {
    let viewModel: WhyNightViewModel
    let cast: WhyCast
    let spoken: String
    @Binding var stage: CGRect
    /// Back to `false` also when the system takes the touch away, which `onEnded` doesn't tell.
    @GestureState private var isTouching = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        // Every frame of the screen, not the words' 30 a second: what he carries stays under his finger.
        SwiftUI.TimelineView(.animation) { context in
            WhyStage(cast: cast, picture: viewModel.table?.picture ?? WhyPicture())
                .onChange(of: context.date) { last, now in viewModel.frame(seconds: now.timeIntervalSince(last)) }
        }
        .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { stage = $0 }
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .updating($isTouching) { _, isTouching, _ in isTouching = true }
                .onChanged { viewModel.touch(at: WhyRoom.place(of: $0.location, in: stage.size)) }
        )
        .padding(.top, DSSpacing.xl)
        .onChange(of: isTouching) { _, isTouching in
            if !isTouching { viewModel.touchEnded() }
        }
        .onChange(of: reduceMotion, initial: true) { _, isOn in viewModel.isResting = isOn }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spoken)
        .accessibilityAddTraits(.isImage)
    }
}

extension WhyCast {
    init(_ players: GamePlayers) {
        self.init(
            dad: GameDad(players.dad),
            childGender: players.child.gender.avatarGender,
            childSkin: players.child.skin.avatarSkin,
            childFeatures: players.child.look.avatarFeatures
        )
    }
}

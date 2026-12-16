import DesignSystem
import HeroArt
import SwiftUI

/// The picture and his finger on it, in a view of its own: the only one that reads the swing, the nappy and the
/// bottle, which change 30 times a second.
struct SwampNightPicture: View {
    let viewModel: SwampNightViewModel
    let cast: SwampCast
    let scene: SwampNightScene
    @Binding var stage: CGRect
    /// Back to `false` also when the system takes the touch away, which `onEnded` doesn't tell.
    @GestureState private var isTouching = false
    @State private var finger = CGPoint.zero

    var body: some View {
        SwampStage(
            cast: cast, picture: scene.picture.stage(nappy: viewModel.nappy), mood: scene.mood.art,
            comforting: scene.picture.comforting(pour: viewModel.pour, hasNotes: scene.hasNotes), sway: viewModel.sway
        )
        // Closer to the two of them while he holds the baby.
        .scaleEffect(viewModel.isHeldClose ? 1.08 : 1, anchor: UnitPoint(x: 0.29, y: 0.6))
        .motion(.easeInOut(duration: 0.7), value: viewModel.isHeldClose)
        .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { stage = $0 }
        .padding(.top, DSSpacing.xl)
        .overlay { GameNoteTrail(note: viewModel.notes, finger: finger) }
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .updating($isTouching) { _, isTouching, _ in isTouching = true }
                .onChanged { drag in
                    let width = GameStage.width(in: stage.size)
                    guard width > 0 else { return }
                    finger = drag.location
                    viewModel.touch(x: drag.location.x / width, y: drag.location.y / width)
                }
        )
        .onChange(of: isTouching) { _, isTouching in
            if !isTouching { viewModel.touchEnded() }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(scene.spoken)
        .accessibilityAddTraits(.isImage)
    }
}

// MARK: - The picture's own words

extension SwampCast {
    init(_ players: SwampPlayers) {
        self.init(
            dad: GameDad(players.dad),
            childGender: players.child.gender.avatarGender,
            childSkin: players.child.skin.avatarSkin,
            childFeatures: players.child.look.avatarFeatures
        )
    }
}

private extension SwampNightScene.Picture {
    func stage(nappy: Double) -> SwampStage.Picture {
        switch self {
        case .holding, .rocking, .singing, .hugging, .feeding: .inArms
        case .changing: .onMat(progress: nappy, way: SwampNightViewModel.nappyWidths)
        case .inCot: .inCot
        }
    }

    func comforting(pour: Double, hasNotes: Bool) -> SwampStage.Comforting {
        switch self {
        case .rocking: .rocking
        case .singing where hasNotes: .singing
        case .hugging: .hugging
        case .feeding: .feeding(pour: pour)
        case .holding, .singing, .changing, .inCot: .holding
        }
    }
}

private extension SwampNightScene.Mood {
    var art: SwampBabyMood {
        switch self {
        case .crying: .crying
        case .sobbing: .sobbing
        case .sniffling: .sniffling
        case .awake: .awake
        case .drowsy: .drowsy
        case .asleep: .asleep
        }
    }
}

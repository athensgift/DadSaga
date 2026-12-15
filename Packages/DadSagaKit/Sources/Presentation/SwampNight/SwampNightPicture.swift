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
            comforting: scene.picture.comforting(pour: viewModel.pour), sway: viewModel.sway
        )
        // Closer to the two of them while he holds the baby.
        .scaleEffect(viewModel.isHeldClose ? 1.08 : 1, anchor: UnitPoint(x: 0.29, y: 0.6))
        .motion(.easeInOut(duration: 0.7), value: viewModel.isHeldClose)
        .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { stage = $0 }
        .padding(.top, DSSpacing.xl)
        .overlay { SwampNoteTrail(note: viewModel.notes, finger: finger) }
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .updating($isTouching) { _, isTouching, _ in isTouching = true }
                .onChanged { drag in
                    let width = SwampStage.width(in: stage.size)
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

/// The notes that leave his finger as he sings: each rises a little and fades. With Reduce Motion it only fades.
private struct SwampNoteTrail: View {
    /// How many have left; a new number is a new note at the finger.
    let note: Int
    let finger: CGPoint
    @State private var notes: [Note] = []

    private struct Note: Identifiable {
        let id: Int
        let place: CGPoint
    }

    var body: some View {
        ZStack {
            ForEach(notes) { note in
                RisingNote(symbol: note.id.isMultiple(of: 3) ? "music.quarternote.3" : "music.note")
                    .position(note.place)
            }
        }
        .onChange(of: note) { _, note in
            notes.append(Note(id: note, place: CGPoint(x: finger.x, y: finger.y - 34)))
            // By now the oldest has faded.
            if notes.count > 6 { notes.removeFirst() }
        }
        .allowsHitTesting(false)
    }
}

private struct RisingNote: View {
    let symbol: String
    @State private var hasRisen = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Image(systemName: symbol)
            .font(DSFont.symbol)
            .foregroundStyle(DSColor.legendary)
            .opacity(hasRisen ? 0 : 1)
            .offset(y: hasRisen && !reduceMotion ? -90 : 0)
            .onAppear { withAnimation(.easeOut(duration: 1.8)) { hasRisen = true } }
    }
}

// MARK: - The picture's own words

extension SwampCast {
    init(_ players: SwampPlayers) {
        self.init(
            style: players.hero.avatarStyle,
            skin: players.heroSkin.avatarSkin,
            features: players.heroAppearance.avatarFeatures,
            items: players.gear.map(\.heroItem),
            medals: players.medals,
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

    func comforting(pour: Double) -> SwampStage.Comforting {
        switch self {
        case .rocking: .rocking
        case .singing: .singing
        case .hugging: .hugging
        case .feeding: .feeding(pour: pour)
        case .holding, .changing, .inCot: .holding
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

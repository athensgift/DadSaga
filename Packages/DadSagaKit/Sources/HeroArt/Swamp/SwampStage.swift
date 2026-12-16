import DesignSystem
import SwiftUI

/// The deck in the Swamp with the dad, the baby, his bed and the cot, fitted into the room it is given (ADR-0133 §4).
/// It stands on `SwampBackdrop`, whose water meets it at `horizon(in:)`.
public struct SwampStage: View {
    public enum Picture: Equatable, Sendable {
        /// The baby in his arms.
        case inArms
        /// From above: the baby on its back on the changing mat, `progress` (0 to 1) of the way to a clean nappy. The
        /// nappies slide `way` widths of the drawing in all.
        case onMat(progress: Double, way: Double)
        /// The baby on its back in its cot, the dad beside it.
        case inCot
    }

    /// What he is doing with the baby in his arms.
    public enum Comforting: Equatable, Sendable {
        case holding, rocking, singing, hugging
        /// With a bottle, tipped by `pour`, from 0 to 1.
        case feeding(pour: Double)
    }

    static let designSize = CGSize(width: 390, height: 300)
    /// Room above the drawing for the tallest hat, a bulb over a turban. Only the Swamp shows there.
    static let headroom: CGFloat = 52

    private let cast: SwampCast
    private let picture: Picture
    private let mood: SwampBabyMood
    private let comforting: Comforting
    private let sway: Double
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    /// - Parameter sway: how far the dad's rocking tilts the deck, in degrees. Reduce Motion leaves it level.
    public init(
        cast: SwampCast, picture: Picture, mood: SwampBabyMood, comforting: Comforting = .holding, sway: Double = 0
    ) {
        self.cast = cast
        self.picture = picture
        self.mood = mood
        self.comforting = comforting
        self.sway = sway
    }

    /// How far down a stage of `size` the water begins, for `SwampBackdrop`.
    public static func horizon(in size: CGSize) -> CGFloat {
        let scale = scale(in: size)
        return size.height - (designSize.height - 88) * scale
    }

    /// How wide the drawing is in a stage of `size`.
    public static func width(in size: CGSize) -> CGFloat { designSize.width * scale(in: size) }

    private static func scale(in size: CGSize) -> CGFloat {
        min(size.width / designSize.width, size.height / (designSize.height + headroom))
    }

    private var isResting: Bool { reduceMotion || isStill }

    public var body: some View {
        GeometryReader { proxy in
            let scale = Self.scale(in: proxy.size)
            TimelineView(.animation(paused: isResting)) { context in
                scene(time: isResting ? nil : context.date.timeIntervalSinceReferenceDate)
            }
            .frame(width: Self.designSize.width, height: Self.designSize.height)
            .scaleEffect(scale, anchor: .bottom)
            // Centred, on the bottom edge.
            .frame(width: proxy.size.width, height: proxy.size.height, alignment: .bottom)
        }
        // The figures' colours, like the place, are the night's.
        .environment(\.colorScheme, .dark)
    }

    @ViewBuilder
    private func scene(time: TimeInterval?) -> some View {
        let pose = time.map { HeroPose(time: $0) } ?? .rest
        if case .onMat(let progress, let way) = picture {
            SwampMat(
                baby: SwampBabyArt.baby(cast, mood: mood, body: .onMat, pose: pose), hand: cast.dad, progress: progress,
                way: Self.designSize.width * way, isResting: isResting
            )
        } else {
            deck(time: time ?? 0, pose: pose)
        }
    }

    private func deck(time: TimeInterval, pose: HeroPose) -> some View {
        // On the water it is never quite still, except under a sleeping baby.
        let bob = isResting || picture == .inCot ? 0 : GameMotion.wave(time / 5) * 0.5
        let isFrogSinging = comforting == .singing || comforting == .rocking
        return ZStack {
            ZStack {
                SwampReeds().position(x: 366, y: 88)
                SwampDeck()
                SwampDadBed().position(x: 104, y: 128)
                GameLantern(flicker: 0.5 + GameMotion.wave(time / 3.1) * 0.5).position(x: 199, y: 40)
                GameCot(baby: picture == .inCot ? SwampBabyArt.baby(cast, mood: mood, body: .onBack) : nil)
                    .scaleEffect(0.9)
                    .position(x: 291, y: 108)
                figure(pose: pose)
                if picture == .inCot {
                    sleep(time: time)
                } else {
                    cry(time: time)
                    if comforting == .singing { notes(time: time) }
                }
            }
            .rotationEffect(.degrees(isResting || picture == .inCot ? 0 : sway + bob), anchor: UnitPoint(x: 0.5, y: 0.72))
            SwampFrog(
                activity: picture == .inCot ? .asleep : isFrogSinging ? .singing : .watching,
                beat: GameMotion.wave(time / 1.6)
            )
            .position(x: 318, y: 276 + GameMotion.wave(time / 4) * 1.5)
            lily.position(x: 64, y: 286 + GameMotion.wave(time / 4.6) * 1.5)
        }
    }

    private var pour: Double? {
        if case .feeding(let pour) = comforting { pour } else { nil }
    }

    /// With the bottle at its mouth it looks up at him and drinks.
    private var shownMood: SwampBabyMood { pour == nil ? mood : .awake }

    private func figure(pose: HeroPose) -> some View {
        let height: CGFloat = 286
        let size = HeroFigure.designSize
        return ArtView(node: SwampDadArt.dad(
            cast, baby: picture == .inCot ? nil : shownMood, isHugging: picture != .inCot && comforting == .hugging,
            bottle: picture == .inCot ? nil : pour, pose: pose
        ))
        .frame(width: size.width, height: size.height)
        .scaleEffect(height / size.height)
        .position(x: picture == .inCot ? 104 : 112, y: 76)
    }

    private var lily: some View {
        ZStack {
            Ellipse().fill(SwampPalette.lily).frame(width: 60, height: 14)
            Circle().fill(SwampPalette.blossom).frame(width: 12).offset(x: 6, y: -7)
        }
    }

    // MARK: What can be heard, drawn

    /// The cry is drawn, never played: arcs leaving the baby, fewer as it calms.
    @ViewBuilder
    private func cry(time: TimeInterval) -> some View {
        let arcs = switch shownMood {
        case .crying: 3
        case .sobbing: 1
        default: 0
        }
        ForEach(0..<arcs, id: \.self) { index in
            let pulse = isResting ? 1 : 0.75 + 0.25 * GameMotion.wave(time / 0.9 - Double(index) * 0.2)
            Circle()
                .trim(from: 0.44, to: 0.56)
                .stroke(SwampPalette.cry.opacity((0.9 - Double(index) * 0.22) * pulse),
                        style: StrokeStyle(lineWidth: 5, lineCap: .round))
                .frame(width: 74 + CGFloat(index) * 30)
                .position(x: 76, y: 132)
        }
    }

    private func notes(time: TimeInterval) -> some View {
        ForEach(0..<3) { index in
            let rise = isResting ? Double(index + 1) / 4 : GameMotion.cycle(time / 3.6 + Double(index) / 3)
            Image(systemName: index == 1 ? "music.quarternote.3" : "music.note")
                .font(.system(size: 17, weight: .bold))
                .foregroundStyle(SwampPalette.firefly)
                .opacity(4 * rise * (1 - rise))
                .position(x: 158 + rise * 30 + CGFloat(index) * 5, y: 66 - rise * 80)
        }
    }

    private func sleep(time: TimeInterval) -> some View {
        ForEach(0..<2) { index in
            let drift = isResting ? 0 : GameMotion.wave(time / 4 + Double(index) / 3) * 2
            Image(systemName: "zzz")
                .font(.system(size: 16 - CGFloat(index) * 5, weight: .black))
                .foregroundStyle(.white.opacity(0.8 - Double(index) * 0.15))
                .position(x: 342 - CGFloat(index) * 16, y: 8 + CGFloat(index) * 18 + drift)
        }
    }
}

/// Changing the nappy, from above, on the dad's bed: his hand stays on the baby all along.
private struct SwampMat: View {
    let baby: ArtNode
    let hand: GameDad
    let progress: Double
    let way: Double
    /// The nappies change places without sliding.
    let isResting: Bool

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 34)
                .fill(LinearGradient(
                    colors: [SwampPalette.blanket, SwampPalette.blanketShade], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 366, height: 292)
            RoundedRectangle(cornerRadius: 26).fill(SwampPalette.mat)
                .overlay { RoundedRectangle(cornerRadius: 26).strokeBorder(SwampPalette.matEdge, lineWidth: 6) }
                .frame(width: 214, height: 268)
            ArtView(node: baby).scaleEffect(2.1).offset(y: -62)
            // The old one leaves to the right and the clean one follows it from the left, as one with his finger.
            if isResting {
                nappy(isClean: progress >= 0.5).offset(y: 38)
            } else {
                nappy(isClean: false).offset(x: progress * way, y: 38)
                nappy(isClean: true).offset(x: (progress - 1) * way, y: 38)
            }
            if progress > 0.8 {
                Sparkle().fill(SwampPalette.firefly).frame(width: 22, height: 22).offset(x: 56, y: 10)
                Sparkle().fill(SwampPalette.firefly).frame(width: 14, height: 14).offset(x: 74, y: 32)
            }
            arm
        }
        .clipShape(RoundedRectangle(cornerRadius: 34))
    }

    private func nappy(isClean: Bool) -> some View {
        UnevenRoundedRectangle(topLeadingRadius: 12, bottomLeadingRadius: 34, bottomTrailingRadius: 34, topTrailingRadius: 12)
            .fill(isClean ? GamePalette.sheet : GamePalette.sheetShade)
            .overlay(alignment: .top) {
                HStack {
                    Capsule().fill(SwampPalette.matEdge).frame(width: 16, height: 8)
                    Spacer()
                    Capsule().fill(SwampPalette.matEdge).frame(width: 16, height: 8)
                }
                .padding(6)
            }
            .frame(width: 84, height: 58)
    }

    /// The dad's arm from the right, his hand on the baby's chest.
    private var arm: some View {
        let width = hand.style.armWidth * 2.4
        return ArtView(node: .group("arm", [
            .shape("sleeve", .capsule, 190, width, hand.style.sleeve(hand.skin), x: 128),
            .shape("cuff", .capsule, 12, width + 3, .solid(hand.style.cuff), x: 36),
            .shape("palm", .ellipse, 34, 28, .solid(.skin(hand.skin, .base)), x: 14),
            .shape("thumb", .capsule, 11, 22, .solid(.skin(hand.skin, .base)), x: 14, y: -13, rotation: .degrees(-24))
        ]))
        .rotationEffect(.degrees(16))
        .offset(x: 22, y: 2)
    }
}

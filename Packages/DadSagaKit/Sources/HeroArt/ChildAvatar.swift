import DesignSystem
import SwiftUI

/// A child companion, drawn in code like `HeroAvatar`. Four age stages, each smaller and rounder the younger the
/// child; gender changes the hair and accessories the dad hasn't chosen, not clothing colours. Idles, blinks and
/// cheers. Honours Reduce Motion.
///
/// Every stage is drawn on the same canvas with its feet on the same ground line, so children of different ages
/// standing side by side keep their real height difference.
public struct ChildAvatar: View {
    public enum Stage: CaseIterable, Sendable {
        /// 0–11 months: sits, has a dummy.
        case baby
        /// 1–2 years: stands, holds a teddy.
        case toddler
        /// 3–5 years.
        case preschooler
        /// 6 years and up: has a school backpack.
        case kid
    }

    public enum Gender: CaseIterable, Sendable {
        case boy, girl
    }

    /// Changes earned by legendary moments.
    public struct Traits: OptionSet, Hashable, Sendable {
        public let rawValue: Int
        public init(rawValue: Int) { self.rawValue = rawValue }

        /// The baby smiles instead of having a dummy.
        public static let smile = Traits(rawValue: 1 << 0)
        /// A first tooth shows in the smile.
        public static let tooth = Traits(rawValue: 1 << 1)
        /// A baby who has walked is drawn standing.
        public static let walks = Traits(rawValue: 1 << 2)
        /// From the first birthday on.
        public static let partyHat = Traits(rawValue: 1 << 3)
    }

    private let stage: Stage
    private let gender: Gender
    private let skin: AvatarSkin
    private let size: CGFloat
    private let cheerTrigger: Int
    private let traits: Traits
    private let features: ChildFeatures
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill
    @State private var isCheering = false
    @State private var hasAppeared = false

    /// - Parameters:
    ///   - size: the canvas height in points. A `kid` fills most of it; a `baby` about half.
    ///   - cheerTrigger: raise this value to make the child cheer. Lowering it does nothing.
    ///   - traits: changes earned by legendary moments.
    ///   - features: the look the dad chose for the child; nothing chosen draws the child's age and gender.
    public init(
        stage: Stage,
        gender: Gender,
        skin: AvatarSkin,
        size: CGFloat = 120,
        cheerTrigger: Int = 0,
        traits: Traits = [],
        features: ChildFeatures = .standard
    ) {
        self.stage = stage
        self.traits = traits
        self.features = features
        self.gender = gender
        self.skin = skin
        self.size = size
        self.cheerTrigger = cheerTrigger
    }

    public static let aspectRatio = ChildFigure.designSize.width / ChildFigure.designSize.height

    public var body: some View {
        // At most 60 frames a second, though the app allows 120: only the toys draw faster (ADR-0146 §4).
        TimelineView(.animation(minimumInterval: 1.0 / 60, paused: reduceMotion || isStill)) { context in
            ChildFigure(
                stage: stage,
                gender: gender,
                skin: skin,
                traits: traits,
                features: features,
                pose: reduceMotion || isStill ? .rest : HeroPose(time: context.date.timeIntervalSinceReferenceDate + 0.7),
                isCheering: isCheering
            )
        }
        .scaleEffect(size / ChildFigure.designSize.height)
        .frame(width: size * Self.aspectRatio, height: size)
        .scaleEffect(hasAppeared || isStill ? 1 : 0.6, anchor: .bottom)
        .opacity(hasAppeared || isStill ? 1 : 0)
        .onChange(of: cheerTrigger) { old, new in if new > old { cheer() } }
        .onAppear {
            // With Reduce Motion it is simply there, without growing in.
            withAnimation(reduceMotion ? nil : .spring(response: 0.5, dampingFraction: 0.6).delay(0.1)) { hasAppeared = true }
        }
        .accessibilityAddTraits(.isImage)
    }

    /// Space between the bottom of the avatar's frame and the ground it stands on, for an avatar of height `size`.
    public static func groundInset(forSize size: CGFloat) -> CGFloat {
        size * ChildFigureArt.groundInset / ChildFigure.designSize.height
    }

    private func cheer() {
        guard !isCheering else { return }
        isCheering = true
        Task {
            try? await Task.sleep(for: .milliseconds(450))
            isCheering = false
        }
    }
}

/// The whole child on a fixed design canvas, drawn from its description. `ChildAvatar` scales it to the requested
/// size.
struct ChildFigure: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    static let designSize = CGSize(width: ChildFigureArt.canvas.width, height: ChildFigureArt.canvas.height)

    let stage: ChildAvatar.Stage
    let gender: ChildAvatar.Gender
    let skin: AvatarSkin
    var traits: ChildAvatar.Traits = []
    var features: ChildFeatures = .standard
    let pose: HeroPose
    let isCheering: Bool

    var body: some View {
        ArtView(node: ChildFigureArt.figure(
            stage: stage, gender: gender, skin: skin, traits: traits, features: features, pose: pose,
            isCheering: isCheering
        ))
        .frame(width: Self.designSize.width, height: Self.designSize.height)
        // With Reduce Motion the cheer shows at once, without the bounce.
        .animation(reduceMotion ? nil : .spring(response: 0.3, dampingFraction: 0.45), value: isCheering)
    }
}

extension ChildAvatar.Stage {
    private static let colors: [Self: [Clothes: Color]] = Dictionary(uniqueKeysWithValues: allCases.map { stage in
        (stage, Dictionary(uniqueKeysWithValues: Clothes.allCases.map { part in (part, Color(stage.clothesPair(part))) }))
    })

    /// Made once per stage and part, so a frame's colour compares equal to the last.
    func color(_ part: Clothes) -> Color {
        Self.colors[self]?[part] ?? Color(clothesPair(part))
    }
}

#Preview("Children") {
    VStack(spacing: DSSpacing.l) {
        ForEach(ChildAvatar.Gender.allCases, id: \.self) { gender in
            HStack(alignment: .bottom, spacing: 0) {
                ForEach(ChildAvatar.Stage.allCases, id: \.self) { stage in
                    ChildAvatar(stage: stage, gender: gender, skin: gender == .boy ? .medium : .mediumDark, size: 140)
                }
            }
        }
    }
    .padding()
    .background(DSColor.background)
}

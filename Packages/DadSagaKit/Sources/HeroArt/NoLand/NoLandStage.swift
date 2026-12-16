import DesignSystem
import SwiftUI

/// The rainy day (ADR-0143), fitted into the room it is given: the porch close up, and then the whole yard. It stands on
/// `NoLandBackdrop`.
public struct NoLandStage: View {
    public enum Scene: Equatable, Sendable {
        case porch(NoLandDressing)
        case yard(NoLandStamping)
    }

    private let cast: NoLandCast
    private let scene: Scene
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    public init(cast: NoLandCast, scene: Scene) {
        self.cast = cast
        self.scene = scene
    }

    public var body: some View {
        // The porch and the yard fade into each other. With Reduce Motion so does each step of a picture.
        let step = reduceMotion ? scene.settled.step : scene.place
        GameCanvas(isResting: reduceMotion || isStill, light: .light) { time in
            ZStack {
                Group {
                    switch reduceMotion ? scene.settled : scene {
                    case .porch(let dressing): NoLandPorchScene(cast: cast, dressing: dressing, time: time)
                    case .yard(let stamping): NoLandYardScene(cast: cast, scene: stamping, time: time)
                    }
                }
                .id(step)
                .transition(.opacity)
            }
            .animation(.easeInOut(duration: 0.45), value: step)
        }
    }
}

extension NoLandStage.Scene {
    /// Which of the three framings: dressing, the yard, the end.
    var place: Int {
        switch self {
        case .porch(let dressing): dressing.isOver ? 2 : 0
        case .yard: 1
        }
    }

    var settled: Self {
        switch self {
        case .porch(var dressing):
            dressing.child = dressing.child.settled
            return .porch(dressing)
        case .yard(let stamping): return .yard(stamping.settled)
        }
    }

    /// A number for each settled picture. What his own finger carries still follows it.
    var step: Int {
        switch self {
        case .porch(let dressing): 100 * (place + 1) + dressing.child.step
        case .yard(let stamping): stamping.step
        }
    }
}

extension NoLandDressing.Child {
    var settled: Self {
        func half(_ part: Double) -> Double { part < 0.1 ? 0 : part < 0.8 ? 0.5 : 1 }
        return switch self {
        case .refusing(let refusal, let much, let from): .refusing(refusal, half(much), from: from)
        case .choosing(let answer, let hand, let part): .choosing(answer, hand: hand, part < 0.4 ? 0.4 : 1)
        case .refusingHats(let refusals, let part): .refusingHats(refusals, part < 0.36 ? 0.18 : part < 0.72 ? 0.54 : 0.9)
        case .leaving: .leaving(1)
        case .waiting, .looking, .holdingOutFoot, .wantingBucket, .keepingFeet, .wrapped: self
        }
    }

    var step: Int {
        switch self {
        case .waiting: 0
        case .refusing(_, let much, _): 1 + Int(much * 2)
        case .looking: 4
        case .choosing(_, _, let part): part < 1 ? 5 : 6
        case .holdingOutFoot: 7
        case .refusingHats(_, let part): part < 0.36 ? 8 : part < 0.72 ? 9 : 10
        case .wantingBucket: 11
        case .keepingFeet: 12
        case .leaving: 13
        case .wrapped: 14
        }
    }
}

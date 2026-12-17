import DesignSystem
import SwiftUI

/// The yard of the puddles (ADR-0143, ADR-0146), fitted into the room it is given. It stands on `NoLandBackdrop`.
public struct NoLandStage: View {
    private let cast: NoLandCast
    private let scene: NoLandStamping
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    public init(cast: NoLandCast, scene: NoLandStamping) {
        self.cast = cast
        self.scene = scene
    }

    public var body: some View {
        // With Reduce Motion each step of the picture fades into the next.
        let step = reduceMotion ? scene.settled.step : 0
        GameCanvas(isResting: reduceMotion || isStill, light: .light) { time in
            ZStack {
                NoLandYardScene(cast: cast, scene: reduceMotion ? scene.settled : scene, time: time)
                    .id(step)
                    .transition(.opacity)
            }
            .animation(.easeInOut(duration: 0.45), value: step)
        }
    }
}

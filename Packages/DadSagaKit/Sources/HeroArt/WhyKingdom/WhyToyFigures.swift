import DesignSystem
import SwiftUI

/// The child of the wordless shadow theatre, sitting in its bed: the middle of its seat is the view's centre. Every value
/// can stop anywhere between its ends, so that nothing in it ever snaps.
public struct WhyToyChild: View {
    public struct Pose: Equatable, Sendable {
        /// -1 to 1, across and down.
        public var look = CGPoint.zero
        /// From a smile, 0, to an open laugh, 1.
        public var joy = 0.0
        /// Where its hands are, from its seat, in its own units.
        public var left = CGPoint(x: -12, y: -5), right = CGPoint(x: 12, y: -5)
        /// Degrees.
        public var tilt = 0.0
        /// Seconds, for its blink, and for what hangs from its head: that stands still with Reduce Motion.
        public var time = 0.0, airTime = 0.0

        public init() {}
    }

    private let cast: WhyCast
    private let pose: Pose

    public init(cast: WhyCast, pose: Pose) {
        self.cast = cast
        self.pose = pose
    }

    /// Where its arms begin, from its seat.
    nonisolated public static let shoulder = CGPoint(x: WhyChildArt.shoulder.x, y: WhyChildArt.shoulder.y)

    public var body: some View {
        ArtView(node: WhyChildArt.watching(cast, pose: pose)).frame(width: 1, height: 1).environment(\.colorScheme, .dark)
    }
}

/// The games' teddy with its foot at the view's centre. `hang`: 0 sitting, 1 hanging from a hand.
public struct WhyToyTeddy: View {
    private let hang: Double, legs: Double, ears: Double, size: Double

    public init(hang: Double, legs: Double, ears: Double, size: Double) {
        self.hang = hang
        self.legs = legs
        self.ears = ears
        self.size = size
    }

    public var body: some View {
        let sit = 1 - min(1, max(0, hang))
        ArtView(node: GameTeddyArt.teddy(GameTeddyPose(
            arms: .init(left: legs * 0.6, right: legs * 0.6), legs: .init(left: legs, right: legs * 0.8), ears: ears, sit: sit,
            turned: 0.55 * sit
        )))
        .scaleEffect(size)
        .offset(y: -(GameTeddyArt.hangingHeight - 24 * sit) * size)
        .frame(width: 260, height: 260)
        .environment(\.colorScheme, .dark)
    }
}
